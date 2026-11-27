package codes.afk.velvet.core.playback

import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import codes.afk.velvet.core.common.Logger
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where the watch's samples come from: the video's surface ([SurfaceSampler]), or a test's stand-in. */
internal fun interface PictureSource {
    /** One small copy of the frame on screen now, measured. */
    suspend fun sample(): PictureSample
}

/**
 * Finds the part of the video's frame its picture fills ([area], [PlayerController.pictureArea]) from a handful of
 * small copies of the frame, taken from [source] while a screen shows the video.
 *
 * A round of samples starts at each video's first frame, after each seek and when the frame's shape changes: a copy as
 * it starts, then one every [EVERY_MS] of playback for [ROUND_MS], until [BarsConsensus] settles. Samples go by the
 * playhead, not the clock, so a paused film is copied once, never again and again as if it agreed with itself; and only
 * while the player shows the frame where it is ([showsFrame]). A new video forgets everything; a seek keeps what has
 * settled (it can only widen it), so the film never zooms out and back in around a jump. A picture the platform will
 * not copy leaves the area unknown until the next video.
 *
 * Runs on [scope] (the main thread, where the player's events arrive); the copies themselves are the source's to make
 * off it.
 */
internal class PictureAreaWatch(
    private val scope: CoroutineScope,
    private val positionMs: () -> Long,
    private val showsFrame: () -> Boolean,
    private val logger: Logger,
) : Player.Listener {
    private val mutableArea = MutableStateFlow<PictureArea?>(null)
    private val consensus = BarsConsensus()
    private var round: Job? = null
    private var awaitingFirstFrame = false
    private var unreadable = false
    private var frameAspect: Float? = null

    /** The picture's part of the frame; null while unknown. */
    val area: StateFlow<PictureArea?>
        get() = mutableArea

    /** What copies the frame: set while a screen shows the video, null while none does. */
    var source: PictureSource? = null

    // Rounds run once the video has a first frame, unless its picture can't be copied.
    private val sampling: Boolean
        get() = !awaitingFirstFrame && !unreadable

    /** New media was handed to the player: nothing is known of its frame, and a round starts at its first frame. */
    fun onNewMedia() {
        stopRound()
        consensus.reset()
        publish()
        awaitingFirstFrame = true
        unreadable = false
        frameAspect = null
    }

    fun release() {
        stopRound()
        source = null
    }

    override fun onRenderedFirstFrame() {
        if (!awaitingFirstFrame) return
        awaitingFirstFrame = false
        startRound(positionMs())
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        if (reason == Player.DISCONTINUITY_REASON_SEEK && sampling) startRound(newPosition.positionMs)
    }

    // Another video track (an adaptive stream's next rendition, say) of another shape has bars of its own; one of the
    // same shape has the same bars at the same fractions, so nothing changes.
    override fun onVideoSizeChanged(videoSize: VideoSize) {
        val aspect = videoSize.displayAspect() ?: return
        val before = frameAspect
        frameAspect = aspect
        if (before == null || abs(aspect - before) <= before * SAME_SHAPE) return
        consensus.reset()
        publish()
        if (sampling) startRound(positionMs())
    }

    private fun startRound(fromMs: Long) {
        val previous = round
        previous?.cancel()
        round = scope.launch {
            // A copy under way finishes first (it writes into the source's one bitmap), and its answer is dropped.
            previous?.join()
            consensus.newRound()
            sampleRound(fromMs)
        }
    }

    // The job is kept: the next round waits for a copy it may still have under way.
    private fun stopRound() {
        round?.cancel()
    }

    private suspend fun sampleRound(fromMs: Long) {
        var dueMs = fromMs
        while (true) {
            awaitPlayhead(dueMs)
            val atMs = positionMs()
            if (atMs > fromMs + ROUND_MS) return
            val sample = withContext(NonCancellable) { source?.sample() ?: PictureSample.NotYet }
            currentCoroutineContext().ensureActive()
            dueMs = atMs + if (sample == PictureSample.NotYet) RETRY_MS else EVERY_MS
            if (take(sample)) return
        }
    }

    /** Takes one sample in; true when the round is over. */
    private fun take(sample: PictureSample): Boolean =
        when (sample) {
            is PictureSample.Counted -> consensus.add(sample).also { publish() }
            PictureSample.Skipped,
            PictureSample.NotYet -> false
            PictureSample.Unreadable -> {
                logger.debug(TAG, "the picture can't be copied: its bars are not looked for")
                unreadable = true
                consensus.reset()
                publish()
                true
            }
        }

    /** Waits until the playhead is at [dueMs] or past it, with the frame there shown. */
    private suspend fun awaitPlayhead(dueMs: Long) {
        while (true) {
            val leftMs = dueMs - positionMs()
            if (leftMs <= 0 && showsFrame()) return
            delay(leftMs.coerceIn(RETRY_MS, EVERY_MS))
        }
    }

    private fun publish() {
        val area = consensus.settled?.area()
        if (area == mutableArea.value) return
        mutableArea.value = area
        if (area != null) logger.debug(TAG, "the picture fills ${describe(area)} of the frame")
    }

    private companion object {
        const val TAG = "PlayerController"

        /** A sample every 10 s of playback: far enough apart to be other shots of the film, a dozen in a round. */
        const val EVERY_MS = 10_000L

        /** A round lasts the first 2 minutes of playback after it starts. */
        const val ROUND_MS = 120_000L

        /** How soon the playhead is looked at again when it is due but not there, or the copy came to nothing. */
        const val RETRY_MS = 1_000L

        /** Frames whose shapes differ by under 1 % are the same shape (a rendition's rounding). */
        const val SAME_SHAPE = .01f

        fun describe(area: PictureArea) =
            String.format(
                Locale.ROOT,
                "%.3f-%.3f across, %.3f-%.3f down",
                area.left,
                area.right,
                area.top,
                area.bottom,
            )
    }
}
