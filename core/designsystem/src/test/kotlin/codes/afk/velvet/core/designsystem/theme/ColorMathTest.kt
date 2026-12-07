package codes.afk.velvet.core.designsystem.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun theFocusInkIsTheAccentsOwnHueDeepOrNearWhite() {
        // Scarlet's light stop at HSL lightness .16, its hue and full saturation kept: 4.97:1, so no step further.
        assertEquals(0x520400, ColorMath.focusInkOn(0xFF5A52, deep = true))
        // Mono's, warm grey: its little saturation is kept too.
        assertEquals(0x2E2A24, ColorMath.focusInkOn(0xE8E6E2, deep = true))
        // Scarlet's deep stop at .97.
        assertEquals(0xFDF2F1, ColorMath.focusInkOn(0xB81F18, deep = false))
    }

    @Test
    fun theFocusInkMovesAwayFromItsAccentOnlyUntilItReads() {
        // On a mid grey, .16 (#292929) is 3.25:1 and .03 (#080808) 4.47:1: the first that reads is .02.
        assertEquals(0x050505, ColorMath.focusInkOn(0x777777, deep = true))
        assertTrue(ColorMath.contrast(0x080808, 0x777777) < ColorMath.AA)
        // Amber's deep stop already reads at .97 (4.51:1), so it stays there.
        assertEquals(0xFFFAF0, ColorMath.focusInkOn(0x9A6B00, deep = false))
    }

    @Test
    fun theFocusInkIsBlackOrWhiteWhenNothingShortOfThemReads() {
        assertEquals(0x000000, ColorMath.focusInkOn(0x333333, deep = true))
        assertEquals(0xFFFFFF, ColorMath.focusInkOn(0xCCCCCC, deep = false))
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
