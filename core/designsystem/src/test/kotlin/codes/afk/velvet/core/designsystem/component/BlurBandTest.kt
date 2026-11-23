package codes.afk.velvet.core.designsystem.component

import codes.afk.velvet.core.designsystem.frost.blurRadiusFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The hero's flowing blur is the mock's (`home4`): five layers, each stronger and starting lower. */
class BlurBandTest {
    @Test
    fun `the five layers are the mock's, anchored where the blur begins`() {
        val mock =
            listOf(
                listOf(2f, 0f, 54f, 1f),
                listOf(5f, 32f, 97f, 1f),
                listOf(10f, 65f, 140f, 1f),
                listOf(18f, 108f, 194f, 1.1f),
                listOf(30f, 162f, 270f, 1.15f),
            )
        assertEquals(
            mock,
            HeroBlurBands.map { listOf(it.sigma.value, it.clearAt.value, it.wholeAt.value, it.saturation) },
        )
    }

    @Test
    fun `each layer is stronger and starts and ends lower than the one before`() {
        HeroBlurBands.zipWithNext().forEach { (above, below) ->
            assertTrue(below.sigma > above.sigma)
            assertTrue(below.clearAt > above.clearAt)
            assertTrue(below.wholeAt > above.wholeAt)
        }
        HeroBlurBands.forEach { assertTrue("a layer fades in over some room", it.wholeAt > it.clearAt) }
    }

    @Test
    fun `a CSS blur's standard deviation becomes the platform's radius`() {
        // The platform's blur has a sigma of 0.57735 r + 0.5: CSS blur(30px) on the POCO (2.75 px a dp) is 82.5 px.
        val radius = blurRadiusFor(30f * POCO_DENSITY)
        assertEquals(30f * POCO_DENSITY, radius * .57735f + .5f, .01f)
    }

    private companion object {
        const val POCO_DENSITY = 2.75f
    }
}
