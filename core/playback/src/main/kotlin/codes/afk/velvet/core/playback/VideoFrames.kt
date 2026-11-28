package codes.afk.velvet.core.playback

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * A copy is this share of the video's size on screen. Glass reads it at about a twentieth (its blur's own scale), so a
 * twelfth loses nothing it shows; a sixth was four times the pixels to read back and upload at every copy (0.66 ms of
 * the render thread's frame on the POCO's little cores, for a 400 x 170 copy).
 */
private const val COPY_SHARE = 12

/** How often the picture is copied while it plays under glass. */
internal const val COPIES_PER_SECOND: Int = 12
private const val MS_PER_SECOND = 1_000L

/**
 * Small copies of the video's picture, for glass that blurs the film behind it (ADR 0015's frost, over the player).
 *
 * The video is on a surface of its own, composited by the system under the window: nothing the window draws can read
 * it, so frost over the video would see only the hole the surface punches. While [wanted] (the screen sets it while any
 * of its glass is shown) the picture is copied ([PixelCopy]) at a twelfth of its size, [COPIES_PER_SECOND] times a
 * second while it plays and once while it is paused, and [VideoStill] draws the latest copy where the video stands, for
 * a backdrop to record. Copying stops the moment nothing wants it. Where the platform cannot copy the picture
 * (protected content, a surface it cannot read) [ready] stays false and the glass is its solid stand-in.
 */
@Stable
public class VideoFrames {
    /** Set while glass over the video is shown. */
    public var wanted: Boolean by mutableStateOf(false)

    /**
     * True once there is a copy to stand behind the glass, and for as long as copying works. Composition reads it, so
     * it changes only then, never with each copy.
     */
    public var ready: Boolean by mutableStateOf(false)
        private set

    /** The latest copy. Read only while drawing: a new one redraws the still and nothing recomposes. */
    internal var latest: ImageBitmap? by mutableStateOf(null)
        private set

    internal var failed: Boolean by mutableStateOf(false)
        private set

    /** A copy taken ahead of the glass ([prepare]) that the glass has not yet started from. */
    internal var primed: Boolean = false

    /** Asks, while no glass is shown, for one copy ahead of the glass that may follow ([prepare]). */
    internal val preparing =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /**
     * Glass may be about to be shown (a finger has come down on the film): copy the picture now, while no frame is
     * being drawn, so the glass's first frame stands on the film as it is rather than as it was when glass last went,
     * and the copy does not hold up the frames that bring the glass. Nothing happens while glass is shown.
     */
    public fun prepare() {
        if (!wanted && !failed) preparing.tryEmit(Unit)
    }

    internal fun show(picture: ImageBitmap) {
        latest = picture
        if (!ready) ready = true
    }

    internal fun fail() {
        failed = true
        ready = false
    }

    /** Where the surface puts the video's frame in its box, zoom and all; null until it has laid it out. */
    internal var placement: FramePlacement? by mutableStateOf(null)
}

/**
 * The latest copy of the video's picture, drawn where the video stands in a box as large as the surface's (see
 * [VideoFrames]), placed as the surface places it, its zoom included. For a backdrop's recording, under glass: on
 * screen the video itself is there.
 *
 * While [held], the copy as it was when it was first drawn here, kept as a picture of its own (the copies take turns in
 * two bitmaps), for glass that is not to follow the film for now: no new copy redraws it.
 */
@Composable
public fun VideoStill(frames: VideoFrames, modifier: Modifier = Modifier, held: Boolean = false) {
    val placement = frames.placement
    // Read without observing: a held still is drawn from this one copy, and no copy after it recomposes anything.
    val pinned = remember(held) { if (held) Snapshot.withoutReadObservation { frames.latest }?.let(::copyOf) else null }
    Spacer(
        modifier.then(placement?.let { Modifier.placedAs(it) } ?: Modifier).drawBehind {
            val picture = if (held) pinned else frames.latest
            if (picture == null) return@drawBehind
            drawImage(
                picture,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.Low,
            )
        }
    )
}

/** A copy of its own of [picture], which the copier would otherwise write over in turn. */
private fun copyOf(picture: ImageBitmap): ImageBitmap =
    picture.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false).asImageBitmap()

/** Copies [view]'s picture into [frames] while they are wanted: steadily while [playing] says so, once otherwise. */
@Composable
internal fun FrameSampling(view: SurfaceView, frames: VideoFrames, playing: Flow<Boolean>) {
    val copier = remember(view) { FrameCopier(view) }
    LaunchedEffect(copier, frames) { sampleFrames(frames, copier, playing) }
}

/** Where copies of the picture come from: the surface ([FrameCopier]), or a test's stand-in. */
internal fun interface FrameSource {
    suspend fun copy(): Copy
}

/**
 * Copies from [source] into [frames] for as long as it is collected: [perSecond] times a second while [playing] and the
 * frames are wanted, once when it pauses (and until there is a first copy), none while nothing wants them but once for
 * each [VideoFrames.prepare]. A source that cannot be copied stops it for good.
 */
internal suspend fun sampleFrames(
    frames: VideoFrames,
    source: FrameSource,
    playing: Flow<Boolean>,
    perSecond: Int = COPIES_PER_SECOND,
) {
    val everyMs = MS_PER_SECOND / perSecond
    snapshotFlow { frames.wanted && !frames.failed }
        .distinctUntilChanged()
        .collectLatest { wanted ->
            if (wanted) {
                // A copy taken ahead of the glass ([VideoFrames.prepare]) is its first: the next comes in turn.
                var primed = frames.primed
                frames.primed = false
                playing.distinctUntilChanged().collectLatest { moving ->
                    if (primed) delay(everyMs)
                    primed = false
                    copyWhile(source, frames, everyMs) { moving }
                }
            } else {
                frames.preparing.collect { frames.primed = copyOnce(source, frames) }
            }
        }
}

/** One copy into [frames]; true if it is there. */
private suspend fun copyOnce(source: FrameSource, frames: VideoFrames): Boolean =
    when (val copy = source.copy()) {
        is Copy.Done -> {
            frames.show(copy.picture)
            true
        }
        Copy.NotYet -> false
        Copy.Failed -> {
            frames.fail()
            false
        }
    }

private suspend fun copyWhile(source: FrameSource, frames: VideoFrames, everyMs: Long, again: () -> Boolean) {
    do {
        copyOnce(source, frames)
        if (frames.failed) return
        delay(everyMs)
    } while (again() || frames.latest == null)
}

/** What one copy came to: a picture, nothing yet (no frame drawn so far), or a surface that cannot be copied. */
internal sealed interface Copy {
    class Done(val picture: ImageBitmap) : Copy

    data object NotYet : Copy

    data object Failed : Copy
}

/**
 * Copies a surface's picture into one of two small bitmaps in turn, so the one being drawn is never the one being
 * written. On Android 14 and later the copy is asked for and answered off the main thread's way; before it, the
 * platform does it while the main thread waits.
 */
private class FrameCopier(private val view: SurfaceView) : FrameSource {
    private val bitmaps = arrayOfNulls<Bitmap>(2)
    private val pictures = arrayOfNulls<ImageBitmap>(2)
    private var next = 0
    private val main = Handler(Looper.getMainLooper())

    override suspend fun copy(): Copy {
        val width = view.width / COPY_SHARE
        val height = view.height / COPY_SHARE
        if (width < 1 || height < 1 || !view.holder.surface.isValid) return Copy.NotYet
        val index = next
        val bitmap = bitmapAt(index, width, height)
        return when (request(bitmap)) {
            PixelCopy.SUCCESS -> {
                next = 1 - index
                Copy.Done(checkNotNull(pictures[index]))
            }
            PixelCopy.ERROR_SOURCE_NO_DATA,
            PixelCopy.ERROR_TIMEOUT -> Copy.NotYet
            else -> Copy.Failed
        }
    }

    private fun bitmapAt(index: Int, width: Int, height: Int): Bitmap {
        val existing = bitmaps[index]
        if (existing != null && existing.width == width && existing.height == height) return existing
        val bitmap = createBitmap(width, height)
        bitmaps[index] = bitmap
        pictures[index] = bitmap.asImageBitmap()
        return bitmap
    }

    private suspend fun request(bitmap: Bitmap): Int = suspendCancellableCoroutine { done ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            requestAsync(bitmap) { done.resume(it) }
        } else {
            PixelCopy.request(view, bitmap, { result -> done.resume(result) }, main)
        }
    }

    // The answer is taken where the copy lands, on the render thread: resuming the copier posts it to the main thread
    // once, where a posting executor would post it twice.
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun requestAsync(bitmap: Bitmap, answer: (Int) -> Unit) {
        val request = PixelCopy.Request.Builder.ofSurface(view).setDestinationBitmap(bitmap).build()
        PixelCopy.request(request, Executor(Runnable::run)) { answer(it.status) }
    }
}
