package codes.afk.velvet.core.designsystem.frost

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The room's grain: the mock's `feTurbulence` noise, white at 6 %. */
class GrainTest {
    private val edge = Frost.GRAIN_TILE_DP
    private val alphas = Grain.alphas(edge, density = 1f).map { it.toInt() and 0xFF }

    @Test
    fun `the grain is a whisper, about 8 levels of 255 on average and never more than 6 percent`() {
        assertEquals(.5 * .06 * 255, alphas.average(), 1.5)
        assertTrue(alphas.max() <= (.06 * 255).toInt() + 1)
    }

    @Test
    fun `the tile joins itself, so it repeats without a seam`() {
        // Stitched noise: the last column runs on into the first as any two neighbouring columns do.
        fun column(x: Int) = (0 until edge).map { alphas[it * edge + x] }
        fun step(a: Int, b: Int) = column(a).zip(column(b)).map { (p, q) -> kotlin.math.abs(p - q) }.average()
        val seam = step(edge - 1, 0)
        val inside = (1 until edge).map { step(it - 1, it) }.average()
        assertTrue("seam $seam against $inside inside", seam < inside * 2)
    }
}
