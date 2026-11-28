package codes.afk.velvet.core.playback

import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackGroup
import androidx.media3.common.util.ConditionVariable
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.drm.DrmSessionEventListener
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MediaSourceEventListener
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.test.utils.FakeAudioRenderer
import androidx.media3.test.utils.FakeClock
import androidx.media3.test.utils.FakeMediaPeriod
import androidx.media3.test.utils.FakeMediaSource
import androidx.media3.test.utils.FakeRenderer
import androidx.media3.test.utils.FakeTimeline
import androidx.media3.test.utils.FakeVideoRenderer
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.RobolectricUtil
import codes.afk.velvet.core.common.Logger
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import org.robolectric.RuntimeEnvironment

/** Formats a fake file offers; text tracks need the extra text renderer the harness installs. */
@OptIn(UnstableApi::class)
internal object TestFormats {
    val video: Format =
        Format.Builder()
            .setSampleMimeType(MimeTypes.VIDEO_H265)
            .setWidth(3840)
            .setHeight(2160)
            .setFrameRate(23.976f)
            .build()

    fun audio(
        language: String,
        mime: String = MimeTypes.AUDIO_AC3,
        channels: Int = 6,
        label: String? = null,
        roles: Int = 0,
    ): Format =
        Format.Builder()
            .setSampleMimeType(mime)
            .setChannelCount(channels)
            .setSampleRate(48_000)
            .setLanguage(language)
            .setLabel(label)
            .setRoleFlags(roles)
            .build()

    fun subtitle(language: String, label: String? = null, selectionFlags: Int = 0): Format =
        Format.Builder()
            .setSampleMimeType(MimeTypes.APPLICATION_SUBRIP)
            .setLanguage(language)
            .setLabel(label)
            .setSelectionFlags(selectionFlags)
            .build()
}

/** Records what the controller logs, so tests can check that no secret reaches the log. */
internal class RecordingLogger : Logger {
    // Loading threads and the warm-up log too, beside the main thread.
    val lines: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

    override fun debug(tag: String, message: String) {
        lines += "$tag: $message"
    }

    override fun warn(tag: String, message: String) {
        lines += "$tag: $message"
    }
}

/** How the fake media behaves when the player prepares it. */
internal sealed interface SourceBehavior {
    /** Prepares at once. */
    data object Plays : SourceBehavior

    /** Never finishes preparing: the player stays in the buffering state. */
    data object Stalls : SourceBehavior

    /** Preparation fails with this HTTP status. */
    data class Fails(val status: Int) : SourceBehavior
}

/**
 * A controller over Media3's test player: fake renderers, a fake clock and a fake media source with the given tracks.
 * [FakeSourceFactory.behavior] says what the next preparation of the media does and can be changed between attempts.
 * The audio renderer refuses the MIME types in [unsupportedAudio], as a device without that decoder does. With
 * [rendersPicture] false the video renderer takes the video and never draws a frame, as a decoder that accepts a stream
 * it can't play does.
 */
@OptIn(UnstableApi::class)
internal class ControllerHarness(
    scope: CoroutineScope,
    tracks: List<Format> = listOf(TestFormats.video, TestFormats.audio("eng")),
    behavior: SourceBehavior = SourceBehavior.Plays,
    durationMs: Long = 100_000,
    unsupportedAudio: Set<String> = emptySet(),
    rendersPicture: Boolean = true,
    answers: AnswerSetup? = null,
) {
    val clock = FakeClock(/* isAutoAdvancing= */ true)
    val logger = RecordingLogger()
    val headers = StreamHeaders()
    val source = FakeSourceFactory(tracks, behavior, durationMs)
    val player: ExoPlayer =
        TestExoPlayerBuilder(RuntimeEnvironment.getApplication())
            .setClock(clock)
            .setMediaSourceFactory(source)
            .setRenderersFactory { handler, video, audio, _, _ ->
                val clockHandler = clock.createHandler(handler.looper, null)
                arrayOf(
                    if (rendersPicture) FakeVideoRenderer(clockHandler, video) else FakeRenderer(C.TRACK_TYPE_VIDEO),
                    object : FakeAudioRenderer(clockHandler, audio) {
                        override fun supportsFormat(format: Format): Int =
                            if (format.sampleMimeType in unsupportedAudio) {
                                RendererCapabilities.create(C.FORMAT_UNSUPPORTED_SUBTYPE)
                            } else {
                                super.supportsFormat(format)
                            }
                    },
                    FakeRenderer(C.TRACK_TYPE_TEXT),
                )
            }
            .build()
    val clearKeyDrm = ClearKeyDrmProvider()
    val parts = EngineParts()

    /** What the controller tells the renderers and the sink: the delays, night mode and dialogue boost. */
    val tuning = PlaybackTuning()
    val controller =
        ExoPlayerController(
            RuntimeEnvironment.getApplication(),
            player,
            headers,
            clearKeyDrm,
            scope,
            logger,
            tuning,
            parts = parts,
            redirects = answers?.redirects,
            answerWithinMs = answers?.withinMs,
        )

    /** Whether the player has drawn a first frame; listened for from the start, so none is missed. */
    var drewFirstFrame: Boolean = false
        private set

    init {
        player.addListener(
            object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    drewFirstFrame = true
                }
            }
        )
    }

    /**
     * Runs the main looper until [condition] holds, and fails after [timeoutMs] of the player's clock (issue #83). The
     * waits of Media3's `TestPlayerRunHelper` and `RobolectricUtil`'s defaults time out on the wall clock, which jumps
     * when the machine sleeps mid-test, so a test failed for a moment it never saw. The player's clock moves only as
     * the player does, and stands still while nothing runs. Every wait of the player tests goes through here.
     */
    fun runUntil(timeoutMs: Long = RobolectricUtil.DEFAULT_TIMEOUT_MS, condition: () -> Boolean) =
        RobolectricUtil.runMainLooperUntil(condition, timeoutMs, player.clock)

    /**
     * Like [runUntil], and fails on an error the player reports meanwhile, as Media3's waits for a state or a frame do:
     * a fatal error at once, a non-fatal load, codec, sink or DRM error when the wait ends.
     */
    private fun runUntilWithoutErrors(condition: () -> Boolean) {
        val errors = ErrorWatch()
        player.addListener(errors)
        player.addAnalyticsListener(errors)
        try {
            runUntil { errors.fatal != null || condition() }
        } finally {
            player.removeListener(errors)
            player.removeAnalyticsListener(errors)
        }
        errors.rethrow()
    }

    fun runUntilState(@Player.State state: Int) = runUntilWithoutErrors { player.playbackState == state }

    fun runUntilFirstFrame() = runUntilWithoutErrors { drewFirstFrame }

    /** Until the player has failed; the error it failed with. */
    fun runUntilError(): PlaybackException {
        runUntil { player.playerError != null }
        return checkNotNull(player.playerError)
    }

    /** Until the player's thread has handled everything asked of it so far, and the main looper what it said back. */
    fun runUntilCommandsHandled() {
        val done = AtomicBoolean(false)
        val back = player.clock.createHandler(Looper.getMainLooper(), null)
        player.clock.createHandler(player.playbackLooper, null).post { back.post { done.set(true) } }
        runUntil { done.get() }
    }

    /**
     * Plays to [positionMs] and stops exactly there: the film stands still once this returns (issue #83).
     *
     * Media3's own `playUntilPosition` leaves the film playing on the player's thread, so where a test then finds the
     * playhead depends on how busy the machine is. Here the player's thread waits at the position until the pause has
     * been asked for, and the main looper waits until the player's thread is done with that moment. In between, the
     * player's clock is never free to move on to another thread's message (it would skip ahead, up to a second, to
     * deliver one, and the film with it), so the pause is the next thing the player does, at the position asked for.
     */
    fun playToAndStop(positionMs: Long) {
        val paused = AtomicBoolean(false)
        player
            .createMessage { _, _ ->
                val pauseAsked = ConditionVariable()
                val momentDone = CountDownLatch(1)
                // Runs on the player's thread after this message, and after the clock's bookkeeping for it.
                Handler(player.playbackLooper).post { momentDone.countDown() }
                player.clock.createHandler(Looper.getMainLooper(), null).post {
                    controller.pause()
                    paused.set(true)
                    pauseAsked.open()
                    momentDone.await()
                }
                player.clock.onThreadBlocked()
                pauseAsked.block()
            }
            .setPosition(positionMs)
            .send()
        val budgetMs = positionMs - player.currentPosition + RobolectricUtil.DEFAULT_TIMEOUT_MS
        controller.play()
        // A player that fails on the way stops its clock, and would never reach the position.
        runUntil(budgetMs) { paused.get() || player.playerError != null }
        player.playerError?.let { throw it }
        runUntilCommandsHandled()
    }
}

/** The errors the player reports while a test waits, kept the way Media3's own waits keep them. */
@OptIn(UnstableApi::class)
private class ErrorWatch : Player.Listener, AnalyticsListener {
    var fatal: PlaybackException? = null
        private set

    private val nonFatal = mutableListOf<Exception>()

    override fun onPlayerError(error: PlaybackException) {
        fatal = error
    }

    override fun onLoadError(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData,
        error: IOException,
        wasCanceled: Boolean,
    ) {
        nonFatal += error
    }

    override fun onAudioSinkError(eventTime: AnalyticsListener.EventTime, audioSinkError: Exception) {
        nonFatal += audioSinkError
    }

    override fun onAudioCodecError(eventTime: AnalyticsListener.EventTime, audioCodecError: Exception) {
        nonFatal += audioCodecError
    }

    override fun onVideoCodecError(eventTime: AnalyticsListener.EventTime, videoCodecError: Exception) {
        nonFatal += videoCodecError
    }

    override fun onDrmSessionManagerError(eventTime: AnalyticsListener.EventTime, error: Exception) {
        nonFatal += error
    }

    fun rethrow() {
        fatal?.let { throw it }
        if (nonFatal.isNotEmpty()) {
            throw IllegalStateException("the player reported errors while the test waited").apply {
                nonFatal.forEach(::addSuppressed)
            }
        }
    }
}

/** A controller that waits [withinMs] for its media's first byte, and forgets where links led in [redirects]. */
internal class AnswerSetup(val withinMs: Long, val redirects: RedirectMemory)

@OptIn(UnstableApi::class)
internal class FakeSourceFactory(
    /** The tracks of the media the player asks for next. */
    var tracks: List<Format>,
    var behavior: SourceBehavior,
    private val durationMs: Long,
) : MediaSource.Factory {
    /** Every item the player asked a source for. */
    val items = mutableListOf<MediaItem>()

    override fun setDrmSessionManagerProvider(drmSessionManagerProvider: DrmSessionManagerProvider) = this

    override fun setLoadErrorHandlingPolicy(loadErrorHandlingPolicy: LoadErrorHandlingPolicy) = this

    override fun getSupportedTypes() = intArrayOf(C.CONTENT_TYPE_OTHER)

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        items += mediaItem
        val window =
            FakeTimeline.TimelineWindowDefinition.Builder()
                .setDurationUs(durationMs * MICROS_PER_MS)
                .setDefaultPositionUs(0)
                .setMediaItem(mediaItem)
                .build()
        val groups = TrackGroupArray(*tracks.map { TrackGroup(it) }.toTypedArray())
        return TestSource(FakeTimeline(window), groups) { behavior }
    }

    private companion object {
        const val MICROS_PER_MS = 1_000L
    }
}

/** A fake source whose periods stall or fail while preparing, as a dying connection does; read anew for each period. */
@OptIn(UnstableApi::class)
private class TestSource(
    private val fakeTimeline: FakeTimeline,
    groups: TrackGroupArray,
    private val behavior: () -> SourceBehavior,
) : FakeMediaSource(fakeTimeline, DrmSessionManager.DRM_UNSUPPORTED, null, null, groups) {
    override fun createMediaPeriod(
        id: MediaSource.MediaPeriodId,
        trackGroupArray: TrackGroupArray,
        allocator: Allocator,
        mediaSourceEventDispatcher: MediaSourceEventListener.EventDispatcher,
        drmSessionManager: DrmSessionManager,
        drmEventDispatcher: DrmSessionEventListener.EventDispatcher,
        transferListener: TransferListener?,
    ): MediaPeriod {
        val now = behavior()
        // The first sample sits at the start of the period, which is before the window when the window is offset.
        val offsetUs = fakeTimeline.getPeriodByUid(id.periodUid, Timeline.Period()).positionInWindowUs
        return object :
            FakeMediaPeriod(
                trackGroupArray,
                allocator,
                TrackDataFactory.singleSampleWithTimeUs(if (offsetUs >= 0) 0 else -offsetUs),
                mediaSourceEventDispatcher,
                drmSessionManager,
                drmEventDispatcher,
                /* deferOnPrepared= */ now != SourceBehavior.Plays,
            ) {
            override fun maybeThrowPrepareError() {
                if (now !is SourceBehavior.Fails) return
                val spec = DataSpec(Uri.parse("https://cdn.example/secret-token/movie.mkv"))
                throw HttpDataSource.InvalidResponseCodeException(
                    now.status,
                    "denied",
                    IOException(),
                    emptyMap(),
                    spec,
                    ByteArray(0),
                )
            }
        }
    }
}
