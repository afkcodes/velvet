package codes.afk.velvet.core.designsystem.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hanji's colour arithmetic, case by case against `hanji_tokens.py` and hanji-web's `color.ts`. */
class ColorMathTest {
    @Test
    fun blendMixesLinearlyAndRoundsHalvesUpAsHanjisTypeScriptDoes() {
        assertEquals(0x080808, ColorMath.blend(0x000000, 0xFFFFFF, 0.03))
        assertEquals(0x1B1B1D, ColorMath.blend(0x111114, 0xFFFFFF, 0.04))
        // 17 + (142 - 17) × .14 is 34.5: Math.round makes it 35 (Python's round, 34).
        assertEquals(0x232033, ColorMath.blend(0x111114, 0x8E7BF0, 0.14))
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
    fun theFocusInkIsTheAccentsOwnHueDeep() {
        // Scarlet at HSL lightness .16, its hue and full saturation kept: 4.97:1, so no step further.
        assertEquals(0x520400, ColorMath.focusInkOn(0xFF5A52))
        // Mono, warm grey: its little saturation is kept too.
        assertEquals(0x2E2A24, ColorMath.focusInkOn(0xE8E6E2))
    }

    @Test
    fun theFocusInkMovesAwayFromItsAccentOnlyUntilItReads() {
        // On a mid grey, .16 (#292929) is 3.25:1 and .03 (#080808) 4.47:1: the first that reads is .02.
        assertEquals(0x050505, ColorMath.focusInkOn(0x777777))
        assertTrue(ColorMath.contrast(0x080808, 0x777777) < ColorMath.AA)
    }

    @Test
    fun theFocusInkIsBlackWhenNothingShortOfItReads() {
        assertEquals(0x000000, ColorMath.focusInkOn(0x333333))
    }

    @Test
    fun readableLeavesAColourThatReadsAlone() {
        assertEquals(0xFF5A52, ColorMath.readable(0xFF5A52, intArrayOf(0x111114, 0x000000)))
    }

    @Test
    fun readableNudgesAColourTowardWhiteUntilItReadsOnTheGroundsAndTheirTints() {
        // A deep red is 2.9:1 on Charcoal: 30 % of the way to white it reads on both papers and their tints of it.
        assertEquals(0xCD625D, ColorMath.readable(0xB81F18, intArrayOf(0x111114, 0x000000)))
        assertTrue(ColorMath.contrast(0xCD625D, 0x111114) >= ColorMath.AA)
    }

    @Test
    fun readableGoesAsFarAsWhiteWhenNothingBetweenReads() {
        assertEquals(0xFFFFFF, ColorMath.readable(0x000000, intArrayOf(0x000000), minimum = 21.0))
    }
}
