package codes.afk.velvet.core.designsystem.component

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.graphics.createBitmap
import codes.afk.velvet.core.testing.TvScreenshotTest
import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Key art with its shades baked in is the picture `HeroArt` under `artShades` draws below Android 12, in one opaque
 * bitmap: TV Home's backdrop, drawn as one pass. Baking it takes a few milliseconds off the main thread and as much
 * memory as the picture (four bytes a pixel), at 1920 x 1080 or, on a lean television, at 1280 x 720.
 */
@Config(sdk = [28])
class ShadedArtBakeTest : TvScreenshotTest() {
    private val alignment = BiasAlignment(horizontalBias = 0.4f, verticalBias = -0.5f)
    private val shades =
        listOf(
            Shade(ShadeEdge.Left, ArtShades.TvLeft),
            Shade(ShadeEdge.Bottom, ArtShades.TvBottom),
            Shade(ShadeEdge.Top, ArtShades.TvTop),
        )

    @Test
    fun theBakedBackdropIsThePictureTheArtAndItsShadesDraw() {
        val art = film(SOURCE_WIDTH, SOURCE_HEIGHT)
        val baked = bakeShadedArt(art, SCREEN_WIDTH, SCREEN_HEIGHT, alignment, shades).asImageBitmap()
        var bakedShown by mutableStateOf(false)
        compose.setContent {
            if (bakedShown) {
                Image(baked, null, Modifier.fillMaxSize().testTag("art"))
            } else {
                Box(Modifier.fillMaxSize().testTag("art")) {
                    HeroArt(BitmapPainter(art.asImageBitmap()), ArtShades.TvSoft, Modifier.fillMaxSize(), alignment)
                    Spacer(Modifier.fillMaxSize().artShades(*shades.toTypedArray()))
                }
            }
        }
        val live = compose.onNodeWithTag("art").captureToImage().toPixelMap()
        bakedShown = true
        val drawn = compose.onNodeWithTag("art").captureToImage().toPixelMap()
        val furthest = furthest(live, drawn)
        assertTrue("at most $MOST_LEVELS levels apart: $furthest", furthest <= MOST_LEVELS)
    }

    @Test
    fun aBakeIsOpaqueAndAsLargeAsItsPixels() {
        val full = timedBake(SCREEN_WIDTH, SCREEN_HEIGHT)
        val lean = timedBake(LEAN_WIDTH, LEAN_HEIGHT)
        println("Bake 1920 x 1080: ${full.first} ms, ${full.second.allocationByteCount} bytes")
        println("Bake 1280 x 720: ${lean.first} ms, ${lean.second.allocationByteCount} bytes")
        assertEquals(SCREEN_WIDTH * SCREEN_HEIGHT * BYTES_PER_PIXEL, full.second.allocationByteCount)
        assertEquals(LEAN_WIDTH * LEAN_HEIGHT * BYTES_PER_PIXEL, lean.second.allocationByteCount)
        assertFalse("opaque: the GPU need not blend it", full.second.hasAlpha())
    }

    /**
     * The median time of baking a picture decoded at [width] x [height] (as the image loader reads it) at that size.
     */
    private fun timedBake(width: Int, height: Int): Pair<Double, Bitmap> {
        val art = film(width, height)
        repeat(WARM_UPS) { bakeShadedArt(art, width, height, alignment, shades).recycle() }
        var last: Bitmap? = null
        val times =
            List(RUNS) {
                last?.recycle()
                val start = System.nanoTime()
                last = bakeShadedArt(art, width, height, alignment, shades)
                (System.nanoTime() - start) / NANOS_PER_MILLI
            }
        return times.sorted()[RUNS / 2] to checkNotNull(last)
    }

    /** A made-up still of a film: a coloured gradient, a light, and a dark band with a hard edge. */
    private fun film(width: Int, height: Int): Bitmap {
        val w = width.toFloat()
        val h = height.toFloat()
        val picture = createBitmap(width, height)
        val canvas = Canvas(picture)
        val paint = Paint()
        paint.shader =
            LinearGradient(0f, 0f, 0f, h, intArrayOf(TEAL, MAROON, AndroidColor.BLACK), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader =
            RadialGradient(
                w * .7f,
                h * .28f,
                w * .28f,
                AndroidColor.WHITE,
                AndroidColor.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        paint.color = AndroidColor.argb(BAND_ALPHA, 0, 0, 0)
        canvas.drawRect(0f, h * .62f, w, h * .74f, paint)
        return picture
    }

    /** The most any channel of any pixel differs between [a] and [b], in levels of 255. */
    private fun furthest(a: PixelMap, b: PixelMap): Int {
        var most = 0
        for (y in 0 until a.height) {
            for (x in 0 until a.width) {
                val p = a[x, y]
                val q = b[x, y]
                most = max(most, levels(p.red, q.red))
                most = max(most, levels(p.green, q.green))
                most = max(most, levels(p.blue, q.blue))
            }
        }
        return most
    }

    private fun levels(a: Float, b: Float): Int = (abs(a - b) * LEVELS + .5f).toInt()

    private companion object {
        const val SCREEN_WIDTH = 1920
        const val SCREEN_HEIGHT = 1080
        const val LEAN_WIDTH = 1280
        const val LEAN_HEIGHT = 720

        /** A backdrop as the add-ons serve it, a little wider than the screen. */
        const val SOURCE_WIDTH = 2000
        const val SOURCE_HEIGHT = 1080
        const val BYTES_PER_PIXEL = 4
        const val WARM_UPS = 3
        const val RUNS = 9
        const val NANOS_PER_MILLI = 1e6
        const val BAND_ALPHA = 120
        const val LEVELS = 255f

        /**
         * Baked in software, the picture is filtered and the shades are laid over it in the bitmap's whole levels,
         * where drawn live they are rounded by the renderer: a few levels apart at most, nowhere a difference to see.
         */
        const val MOST_LEVELS = 3
        val TEAL = AndroidColor.rgb(40, 140, 160)
        val MAROON = AndroidColor.rgb(110, 30, 40)
    }
}
