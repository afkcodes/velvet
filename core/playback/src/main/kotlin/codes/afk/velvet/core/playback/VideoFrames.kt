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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.suspendCancellableCoroutine

/** A copy is this share of the video's size on screen: glass blurs it far past what a sixth loses. */
private const val COPY_SHARE = 6

/** How often the picture is copied while it plays under glass. */
internal const val COPIES_PER_SECOND: Int = 12
private const val MS_PER_SECOND = 1_000L

/**
 * Small copies of the video's picture, for glass that blurs the film behind it (ADR 0015's frost, over the player).
 *
 * The video is on a surface of its own, composited by the system under the window: nothing the window draws can read
 * it, so frost over the video would see only the hole the surface punches. While [wanted] (the screen sets it while any
 * of its glass is shown) the picture is copied ([PixelCopy]) at a sixth of its size, [COPIES_PER_SECOND] times a second
 * while it plays and once while it is paused, and [VideoStill] draws the latest copy where the video stands, for a
 * backdrop to record. Copying stops the moment nothing wants it. Where the platform cannot copy the picture (protected
 * content, a surface it cannot read) [ready] stays false and the glass is its solid stand-in.
 */
@Stable
public class VideoFrames {
    /** Set while glass over the video is shown. */
    public var wanted: Boolean by mutableStateOf(false)

    /** True once there is a copy to stand behind the glass, and for as long as copying works. */
    public val ready: Boolean by derivedStateOf { latest != null && !failed }

    internal var latest: ImageBitmap? by mutableStateOf(null)
    internal var failed: Boolean by mutableStateOf(false)

    /** Where the video stands in the box the surface fills, in that box's pixels. */
    internal var area: Rect by mutableStateOf(Rect.Zero)
}

/**
 * The latest copy of the video's picture, drawn where the video stands in a box as large as the surface's (see
 * [VideoFrames]). For a backdrop's recording, under glass: on screen the video itself is there.
 */
@Composable
public fun VideoStill(frames: VideoFrames, modifier: Modifier = Modifier) {
    Spacer(
        modifier.drawBehind {
            val picture = frames.latest ?: return@drawBehind
            val area = frames.area
            drawImage(
                picture,
                dstOffset = IntOffset(area.left.roundToInt(), area.top.roundToInt()),
                dstSize = IntSize(area.width.roundToInt(), area.height.roundToInt()),
                filterQuality = FilterQuality.Low,
            )
        }
    )
}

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
 * frames are wanted, once when it pauses (and until there is a first copy), none while nothing wants them. A source
 * that cannot be copied stops it for good.
 */
internal suspend fun sampleFrames(
    frames: VideoFrames,
    source: FrameSource,
    playing: Flow<Boolean>,
    perSecond: Int = COPIES_PER_SECOND,
) {
    snapshotFlow { frames.wanted && !frames.failed }
        .distinctUntilChanged()
        .collectLatest { wanted ->
            if (wanted) {
                playing.distinctUntilChanged().collectLatest { moving ->
                    copyWhile(source, frames, MS_PER_SECOND / perSecond) { moving }
                }
            }
        }
}

private suspend fun copyWhile(source: FrameSource, frames: VideoFrames, everyMs: Long, again: () -> Boolean) {
    do {
        when (val copy = source.copy()) {
            is Copy.Done -> frames.latest = copy.picture
            Copy.NotYet -> Unit
            Copy.Failed -> {
                frames.failed = true
                return
            }
        }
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

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun requestAsync(bitmap: Bitmap, answer: (Int) -> Unit) {
        val request = PixelCopy.Request.Builder.ofSurface(view).setDestinationBitmap(bitmap).build()
        PixelCopy.request(request, Executor { main.post(it) }) { answer(it.status) }
    }
}
