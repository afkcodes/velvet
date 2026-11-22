package codes.afk.velvet.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoLuminanceTest {
    private val clear = 0x00000000
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val darkGrey = 0xFF303030.toInt()

    @Test
    fun `a transparent background does not count`() {
        // Mostly clear, with white lettering: bright.
        val pixels = IntArray(100) { if (it < 10) white else clear }
        assertEquals(1f, meanLogoLuminance(pixels), 0.001f)
    }

    @Test
    fun `a black logo on a clear background is dark`() {
        val pixels = IntArray(100) { if (it < 10) black else clear }
        assertTrue(meanLogoLuminance(pixels) < DARK_LOGO_BELOW)
    }

    @Test
    fun `dark grey lettering is dark and light lettering is not`() {
        assertTrue(meanLogoLuminance(intArrayOf(darkGrey, darkGrey)) < DARK_LOGO_BELOW)
        assertFalse(meanLogoLuminance(intArrayOf(0xFFC8C8C8.toInt(), white)) < DARK_LOGO_BELOW)
    }

    @Test
    fun `a half transparent pixel counts half as much`() {
        val half = 0x80FFFFFF.toInt()
        // One opaque black and one half-opaque white: (0 * 1 + 1 * 0.5) / 1.5.
        assertEquals(1f / 3f, meanLogoLuminance(intArrayOf(black, half)), 0.01f)
    }

    @Test
    fun `a logo with nothing visible is not called dark`() {
        assertFalse(meanLogoLuminance(IntArray(4) { clear }) < DARK_LOGO_BELOW)
    }
}
