package codes.afk.velvet.core.playback

import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.view.PixelCopy
import android.view.Surface
import android.view.SurfaceView
import androidx.core.graphics.createBitmap
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Copies the frame on [view]'s surface into one small bitmap ([WIDTH] by [HEIGHT]) and measures its bars there
 * ([BarMeter]), for [PictureAreaWatch]. The copy is the video's own frame, scaled down (PixelCopy reads the surface's
 * buffer, not the screen), so nothing drawn over the video is in it.
 *
 * Everything but reading which surface to copy happens on the sampling thread, never the main one: before Android 14
 * the platform makes the copy while the thread that asked waits. The bitmap, its pixels and the meter's counts are made
 * once and reused, so a sample allocates nothing but its answer. One sample at a time: the watch never asks for the
 * next before the last has answered.
 */
internal class SurfaceSampler(private val view: SurfaceView) : PictureSource {
    private val bitmap: Bitmap by lazy { createBitmap(WIDTH, HEIGHT) }
    private val pixels by lazy { IntArray(WIDTH * HEIGHT) }
    private val meter by lazy { BarMeter(WIDTH, HEIGHT) }

    override suspend fun sample(): PictureSample {
        val surface = view.holder.surface
        if (!surface.isValid) return PictureSample.NotYet
        return suspendCancellableCoroutine { done ->
            SamplingThread.handler.post { copy(surface) { done.resume(it) } }
        }
    }

    /** On the sampling thread: asks for the copy, which answers there too. */
    private fun copy(surface: Surface, answer: (PictureSample) -> Unit) {
        try {
            PixelCopy.request(surface, bitmap, { answer(read(it, surface)) }, SamplingThread.handler)
        } catch (_: IllegalArgumentException) {
            // The surface went between the check and the request.
            answer(PictureSample.NotYet)
        }
    }

    private fun read(result: Int, surface: Surface): PictureSample =
        when (result) {
            PixelCopy.SUCCESS -> {
                bitmap.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
                meter.measure(pixels)
            }
            PixelCopy.ERROR_SOURCE_NO_DATA,
            PixelCopy.ERROR_TIMEOUT -> PictureSample.NotYet
            // A surface that went while it was copied says nothing of the picture; one still there refused it.
            else -> if (surface.isValid) PictureSample.Unreadable else PictureSample.NotYet
        }

    private companion object {
        /**
         * The copy is 192 by 108: small enough to cost nothing (81 KB, a downscale on the GPU), large enough to place a
         * bar's edge within 1 % of the frame. Every frame is stretched to this 16:9 shape, which fractions don't mind.
         */
        const val WIDTH = 192
        const val HEIGHT = 108
    }
}

/**
 * The one thread the process copies frames on, started the first time a frame is sampled and kept: a handful of copies
 * a film never pay for a thread each, and a copy under way always has a thread to answer on.
 */
private object SamplingThread {
    val handler: Handler by lazy { Handler(HandlerThread("velvet-picture").apply { start() }.looper) }
}
