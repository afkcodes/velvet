package codes.afk.velvet.core.designsystem.frost

import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The room's bake against what the mock's `blur(60px) saturate(1.25) brightness(.72)` gives. */
class RoomBakeTest {
    private fun solid(argb: Int) = IntArray(RoomBake.SAMPLE * RoomBake.SAMPLE) { argb }

    private fun IntArray.at(x: Int, y: Int) = this[y * RoomBake.EDGE + x]

    private fun Int.alpha() = (this ushr 24) and 0xFF

    private fun Int.red() = (this shr 16) and 0xFF

    private fun Int.green() = (this shr 8) and 0xFF

    private fun Int.blue() = this and 0xFF

    private val centre = RoomBake.EDGE / 2

    @Test
    fun `the picture is 900 dp of art with room for the blur to spread past its edges`() {
        assertEquals(6.4f, RoomBake.SIGMA, .001f)
        assertEquals(RoomBake.SAMPLE + 2 * RoomBake.PAD, RoomBake.EDGE)
        assertTrue("three standard deviations of margin", RoomBake.PAD >= 3 * RoomBake.SIGMA)
    }

    @Test
    fun `three box blurs add up to the Gaussian of the CSS blur`() {
        val radii = RoomBake.boxesFor(RoomBake.SIGMA, 3)
        // A box of width w has a variance of (w² - 1) / 12; boxes in a row add their variances.
        val sigma = sqrt(radii.sumOf { r -> ((2 * r + 1) * (2 * r + 1) - 1) / 12.0 })
        assertEquals(RoomBake.SIGMA.toDouble(), sigma, .5)
    }

    @Test
    fun `a grey picture keeps its grey, at 72 percent, in the middle`() {
        val baked = RoomBake.bake(solid(0xFF808080.toInt()))
        val middle = baked.at(centre, centre)
        assertEquals(255, middle.alpha())
        // Saturation leaves a grey alone; brightness .72 takes 128 to 92.
        listOf(middle.red(), middle.green(), middle.blue()).forEach { assertEquals(92.0, it.toDouble(), 1.0) }
    }

    @Test
    fun `a coloured picture gets more saturated and darker`() {
        val baked = RoomBake.bake(solid(0xFFC08040.toInt())).at(centre, centre)
        // CSS saturate(1.25) on (192, 128, 64), then .72: the red rises above its share, the blue falls below it.
        val luminance = .2126 * 192 + .7152 * 128 + .0722 * 64
        val red = (luminance + (192 - luminance) * 1.25) * .72
        val blue = (luminance + (64 - luminance) * 1.25) * .72
        assertEquals(red, baked.red().toDouble(), 1.5)
        assertEquals(blue, baked.blue().toDouble(), 1.5)
    }

    @Test
    fun `the edges fade into what is outside the picture, as a CSS blur does`() {
        val baked = RoomBake.bake(solid(0xFFFFFFFF.toInt()))
        assertEquals("nothing left at the corner", 0, baked.at(0, 0).alpha())
        val atEdge = baked.at(RoomBake.PAD, centre).alpha()
        assertTrue("half covered on the picture's own edge: $atEdge", abs(atEdge - 128) < 16)
        assertEquals(255, baked.at(centre, centre).alpha())
    }

    @Test
    fun `a sample of the wrong size is refused`() {
        assertThrows(IllegalArgumentException::class.java) { RoomBake.bake(IntArray(10)) }
    }
}
