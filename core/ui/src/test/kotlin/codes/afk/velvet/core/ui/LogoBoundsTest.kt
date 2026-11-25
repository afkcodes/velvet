package codes.afk.velvet.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogoBoundsTest {
    private val clear = 0x00000000
    private val white = 0xFFFFFFFF.toInt()
    private val faint = 0x0AFFFFFF // alpha 10: 3.9 %, below the threshold
    private val visible = 0x0BFFFFFF // alpha 11: above it

    /** A [width] by [height] picture, clear except for [lettering] filled with [color]. */
    private fun picture(width: Int, height: Int, lettering: PixelBounds, color: Int = white): IntArray =
        IntArray(width * height) { i ->
            val x = i % width
            val y = i / width
            if (x in lettering.left until lettering.right && y in lettering.top until lettering.bottom) color else clear
        }

    @Test
    fun `margins on every side are trimmed, keeping one pixel of safety`() {
        val pixels = picture(20, 16, PixelBounds(left = 4, top = 5, right = 15, bottom = 11))
        assertEquals(PixelBounds(3, 4, 16, 12), opaqueBounds(pixels, 20, 16))
    }

    @Test
    fun `margins on one side only are trimmed on that side`() {
        // Lettering from the left edge to x 14, and from y 6 to the bottom.
        val pixels = picture(20, 16, PixelBounds(left = 0, top = 6, right = 15, bottom = 16))
        assertEquals(PixelBounds(0, 5, 16, 16), opaqueBounds(pixels, 20, 16))
    }

    @Test
    fun `a picture with no margins is kept whole`() {
        val pixels = IntArray(20 * 16) { white }
        assertEquals(PixelBounds(0, 0, 20, 16), opaqueBounds(pixels, 20, 16))
    }

    @Test
    fun `a fully transparent picture has no bounds`() {
        assertNull(opaqueBounds(IntArray(20 * 16), 20, 16))
    }

    @Test
    fun `pixels under four percent are not lettering`() {
        val pixels = picture(20, 16, PixelBounds(2, 2, 18, 14), faint)
        assertNull(opaqueBounds(pixels, 20, 16))
        val seen = picture(20, 16, PixelBounds(2, 2, 18, 14), visible)
        assertEquals(PixelBounds(1, 1, 19, 15), opaqueBounds(seen, 20, 16))
    }

    @Test
    fun `a one pixel picture is its own bounds`() {
        assertEquals(PixelBounds(0, 0, 1, 1), opaqueBounds(intArrayOf(white), 1, 1))
        assertNull(opaqueBounds(intArrayOf(clear), 1, 1))
    }

    @Test
    fun `bounds know their size`() {
        val bounds = PixelBounds(3, 4, 16, 12)
        assertEquals(13, bounds.width)
        assertEquals(8, bounds.height)
    }
}
