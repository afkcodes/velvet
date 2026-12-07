package codes.afk.velvet.core.designsystem.theme

import org.junit.Assert.assertEquals
import org.junit.Test

/** Hanji's colour arithmetic, case by case against `hanji_tokens.py` and hanji-web's `color.ts`. */
class ColorMathTest {
    @Test
    fun blendMixesLinearlyAndRoundsHalvesUpAsHanjisTypeScriptDoes() {
        assertEquals(0x080808, ColorMath.blend(0x000000, 0xFFFFFF, 0.03))
        assertEquals(0xF7F5F0, ColorMath.blend(0xF0ECE3, 0xFFFFFF, 0.45))
        // 240 + (15 - 240) × .14 is 208.5: Math.round makes it 209 (Python's round, 208).
        assertEquals(0xD1DDD4, ColorMath.blend(0xF0ECE3, 0x0F7F76, 0.14))
        assertEquals(0x123456, ColorMath.blend(0x123456, 0xFFFFFF, 0.0))
        assertEquals(0xFFFFFF, ColorMath.blend(0x123456, 0xFFFFFF, 1.5))
    }

    @Test
    fun contrastIsWcagsRatio() {
        assertEquals(21.0, ColorMath.contrast(0x000000, 0xFFFFFF), 0.001)
        assertEquals(1.0, ColorMath.contrast(0x777777, 0x777777), 0.001)
        // hanji-web #1's case: white on Scarlet's dark stop is 3.07:1.
        assertEquals(3.07, ColorMath.contrast(0xFFFFFF, 0xFF5A52), 0.01)
    }

    @Test
    fun aLabelOnAFillIsWhicheverInkReadsBetter() {
        assertEquals(ColorMath.NEAR_BLACK, ColorMath.bestInkOn(0xFF5A52))
        assertEquals(0xFFFFFF, ColorMath.bestInkOn(0xB81F18))
        assertEquals(ColorMath.NEAR_BLACK, ColorMath.bestInkOn(0xE8E6E2))
    }

    @Test
    fun readableLeavesAColourThatReadsAlone() {
        assertEquals(0xFF5A52, ColorMath.readable(0xFF5A52, intArrayOf(0x111114, 0x000000)))
    }

    @Test
    fun readableNudgesAColourTowardTheGroundsOppositeUntilItReadsOnTheGroundAndItsTint() {
        // Scarlet's light stop on Paper: 4.5:1 on the paper but not on its own tint, so 2 % toward black.
        assertEquals(0xB41E18, ColorMath.readable(0xB81F18, intArrayOf(0xF0ECE3)))
        // Amber is far too light on Paper.
        assertEquals(0x7E5800, ColorMath.readable(0x9A6B00, intArrayOf(0xF0ECE3)))
    }

    @Test
    fun readableGoesAsFarAsTheGroundsOppositeWhenNothingBetweenReads() {
        assertEquals(0x000000, ColorMath.readable(0xFFFFFF, intArrayOf(0xFFFFFF), minimum = 21.0))
    }
}
