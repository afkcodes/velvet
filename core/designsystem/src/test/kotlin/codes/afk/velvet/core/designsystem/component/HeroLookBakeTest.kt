package codes.afk.velvet.core.designsystem.component

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The title page's hero look, baked in software (`FlowingBlurArt`'s, ADR 0015): the art sharp above where the blur
 * begins, softer and darker below, whole to [SOLID_TO] of the height and clear at the foot. Each blur is made at the
 * smallest size that holds it, as the platform's own blur is.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HeroLookBakeTest {
    @Test
    fun `each band's blur is made at the smallest size that holds it, within the platform's four pixels`() {
        val sigmas = HeroBlurBands.map { it.sigma.value * POCO_DENSITY }
        assertEquals(listOf(1, 2, 3, 4, 5), sigmas.map(::levelFor))
        sigmas.forEach { sigma ->
            val left = sigmaAtLevel(sigma, levelFor(sigma))
            assertTrue("$sigma px is $left at its size", left in 2f..4f)
        }
        assertEquals("a blur already small enough is made where it is", 0, levelFor(3f))
        assertEquals(3f, sigmaAtLevel(3f, 0), 1e-6f)
    }

    @Test
    fun `above where the blur and its shade begin, the look is the art as the hero cuts it, untouched`() {
        val base = prepareHeroArt(stripes(), WIDTH, HEIGHT, DENSITY)
        val look = base.bakeLook(BLUR_TOP, SOLID_TO)
        val clearTo = (BLUR_TOP - LowShade.ClearAbove.value * DENSITY).toInt()
        for (y in 0 until clearTo step ROW_STEP) {
            for (x in 0 until WIDTH) assertEquals("$x, $y", base.sharp.getPixel(x, y), look.getPixel(x, y))
        }
    }

    @Test
    fun `below it the art is blurred, more the lower it is`() {
        val base = prepareHeroArt(stripes(), WIDTH, HEIGHT, DENSITY)
        val look = base.bakeLook(BLUR_TOP, SOLID_TO)
        val sharp = spread(base.sharp, ABOVE)
        val first = spread(look, (BLUR_TOP + FIRST_BAND_WHOLE).toInt())
        val deep = spread(look, (BLUR_TOP + DEEP).toInt())
        assertEquals("the art's stripes, sharp", sharp, spread(look, ABOVE))
        assertTrue("softer where the first blur is whole: $first of $sharp", first < sharp / 2)
        assertTrue("softer still lower down: $deep of $first", deep < first)
    }

    @Test
    fun `it is whole down to its solid share of the height, then fades out to clear at the foot`() {
        val look = prepareHeroArt(stripes(), WIDTH, HEIGHT, DENSITY).bakeLook(BLUR_TOP, SOLID_TO)
        assertEquals(OPAQUE, Color.alpha(look.getPixel(WIDTH / 2, (HEIGHT * SOLID_TO).toInt() - 1)))
        val midway = Color.alpha(look.getPixel(WIDTH / 2, (HEIGHT * (1f + SOLID_TO) / 2f).toInt()))
        assertTrue("half faded half way down the fade: $midway", midway in HALF_FROM..HALF_TO)
        assertTrue(Color.alpha(look.getPixel(WIDTH / 2, HEIGHT - 1)) < NEARLY_CLEAR)
    }

    @Test
    fun `the art is cut to fill the hero, anchored at the hero's place, whatever its own size`() {
        // A wide picture fills the hero's height and is cut either side, evenly: its middle column is the hero's.
        val wide = createBitmap(WIDE_ART, HEIGHT / 2)
        Canvas(wide).apply {
            drawColor(Color.BLUE)
            drawRect(WIDE_ART / 2f - 1f, 0f, WIDE_ART / 2f + 1f, HEIGHT / 2f, Paint().apply { color = Color.RED })
        }
        val sharp = prepareHeroArt(wide, WIDTH, HEIGHT, DENSITY).sharp
        val middle = sharp.getPixel(WIDTH / 2, 10)
        assertTrue(
            "the art's middle in the hero's: ${Integer.toHexString(middle)}",
            Color.red(middle) > Color.blue(middle),
        )
        assertEquals(Color.BLUE, sharp.getPixel(2, 10))
    }

    @Test
    fun `the deeper blurs are saturated as the mock's are, each channel away from the grey, the grey kept`() {
        val warm = createBitmap(SMALL, SMALL).apply { eraseColor(Color.rgb(WARM_RED, WARM_GREEN, WARM_BLUE)) }
        val pixels = Pixels.of(warm)
        pixels.saturate(MORE_SATURATED)
        val out = pixels.toBitmap().getPixel(0, 0)
        assertTrue("red goes up: ${Color.red(out)}", Color.red(out) > WARM_RED)
        assertTrue("blue goes down: ${Color.blue(out)}", Color.blue(out) < WARM_BLUE)
        assertEquals("unsaturated, it is as it was", Color.rgb(WARM_RED, WARM_GREEN, WARM_BLUE), saturated(warm, 1f))
    }

    @Test
    fun `a blur of a flat picture leaves it flat to its edges, its edges clamped`() {
        val flat = createBitmap(SMALL, SMALL).apply { eraseColor(Color.rgb(WARM_RED, WARM_GREEN, WARM_BLUE)) }
        val pixels = Pixels.of(flat)
        pixels.blur(FLAT_SIGMA)
        val out = pixels.toBitmap()
        assertEquals("a corner does not darken", flat.getPixel(0, 0), out.getPixel(0, 0))
        assertEquals(flat.getPixel(SMALL / 2, SMALL / 2), out.getPixel(SMALL / 2, SMALL / 2))
    }

    private fun saturated(picture: Bitmap, saturation: Float): Int {
        val pixels = Pixels.of(picture)
        pixels.saturate(saturation)
        return pixels.toBitmap().getPixel(0, 0)
    }

    /** Black and white stripes 4 pixels wide, as sharp a picture as there is. */
    private fun stripes(): Bitmap {
        val art = createBitmap(ART_WIDTH, ART_HEIGHT)
        val canvas = Canvas(art)
        canvas.drawColor(Color.BLACK)
        val white = Paint().apply { color = Color.WHITE }
        for (x in 0 until ART_WIDTH step STRIPE * 2) canvas.drawRect(
            x.toFloat(),
            0f,
            x + STRIPE.toFloat(),
            ART_HEIGHT.toFloat(),
            white,
        )
        return art
    }

    /** How far the green of row [y] goes between its darkest and lightest, in the middle half of the width. */
    private fun spread(picture: Bitmap, y: Int): Int {
        val greens = (WIDTH / 4 until WIDTH * 3 / 4).map { Color.green(picture.getPixel(it, y)) }
        return greens.max() - greens.min()
    }

    private companion object {
        const val SMALL = 16
        const val WARM_RED = 200
        const val WARM_GREEN = 120
        const val WARM_BLUE = 60
        const val MORE_SATURATED = 1.15f
        const val FLAT_SIGMA = 3f
        const val POCO_DENSITY = 2.75f
        const val DENSITY = 1f
        const val WIDTH = 360
        const val HEIGHT = 540
        const val ART_WIDTH = 360
        const val ART_HEIGHT = 540
        const val WIDE_ART = 960
        const val STRIPE = 4
        const val BLUR_TOP = 200f
        const val SOLID_TO = .6f
        const val ROW_STEP = 7
        const val ABOVE = 60
        const val FIRST_BAND_WHOLE = 54f
        const val DEEP = 120f
        const val OPAQUE = 255
        const val HALF_FROM = 100
        const val HALF_TO = 155
        const val NEARLY_CLEAR = 8
    }
}
