package codes.afk.velvet.core.designsystem.frost

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The frost's arithmetic, each piece as the Home mock's stylesheet writes it. */
class FrostMathTest {
    @Test
    fun `a CSS blur is a standard deviation and Android asks for a radius`() {
        // Back through the platform's own `sigma = radius * .57735 + .5`.
        listOf(26f, 14f, 8f, 3.6f).forEach { sigma -> assertEquals(sigma, blurRadiusFor(sigma) * .57735f + .5f, .001f) }
        assertEquals("a blur too small to matter is none, never a negative radius", 0f, blurRadiusFor(.1f), 0f)
    }

    @Test
    fun `glass blurs small enough that Skia need not shrink its input itself`() {
        // The POCO, and a phone with more pixels and one with fewer.
        listOf(2.75f, 3.5f, 2f).forEach { density ->
            val sigma = Frost.Blur.value * density * glassBlurScale(density)
            assertTrue("a sigma of $sigma at $density", sigma <= 4f)
        }
        assertEquals("on the POCO, about a twentieth", .05f, glassBlurScale(2.75f), .001f)
        assertTrue("never more pixels than a strip's", glassBlurScale(.5f) <= Frost.STRIP_INPUT_SCALE)
    }

    @Test
    fun `the status bar strip is ink at 62 percent under the clock and clear at its foot`() {
        assertEquals(.62f, stripInkAlpha(0f), .001f)
        // `linear-gradient(.62, 0)` under a mask solid to 45 % and clear at 100 %.
        assertEquals(.62f * .55f, stripInkAlpha(.45f), .001f)
        assertEquals(.62f * .3f * (.3f / .55f), stripInkAlpha(.7f), .001f)
        assertEquals(0f, stripInkAlpha(1f), .001f)
    }

    @Test
    fun `the strip's ink only ever grows toward the clock`() {
        val steps = (0..20).map { it / 20f }
        val top = steps.map { stripInkAlpha(it) }
        assertEquals("darkest under the clock", top, top.sortedDescending())
    }
}
