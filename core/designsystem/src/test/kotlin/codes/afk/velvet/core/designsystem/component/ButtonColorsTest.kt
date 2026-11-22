package codes.afk.velvet.core.designsystem.component

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonColorsTest {
    @Test
    fun anUnfocusedPrimaryStepsBackToSeventyTwoPercentBrightness() {
        val rest = restingTint(Color.White)
        // White has no colour to desaturate, so only the brightness drops.
        assertEquals(0.72f, rest.red, 0.005f)
        assertEquals(0.72f, rest.green, 0.005f)
        assertEquals(0.72f, rest.blue, 0.005f)
    }

    @Test
    fun anUnfocusedPrimaryLosesTenPercentOfItsSaturation() {
        val tint = Color(0xFFE18F70)
        val rest = restingTint(tint)
        fun spread(color: Color) = maxOf(color.red, color.green, color.blue) - minOf(color.red, color.green, color.blue)
        // Saturation scales the spread of the channels, brightness scales it again.
        assertEquals(spread(tint) * 0.9f * 0.72f, spread(rest), 0.005f)
        assertTrue("darker than the focused tint", rest.red < tint.red)
    }

    @Test
    fun theTintKeepsItsAlpha() {
        assertEquals(0.5f, restingTint(Color(0.5f, 0.5f, 0.5f, 0.5f)).alpha, 0.01f)
    }

    @Test
    fun aPhonePrimaryIsAlwaysTheFullTintBecauseItHasNoFocusToStepBackFrom() {
        val tint = Color(0xFF5BACF6)
        assertEquals(tint, phoneButtonColors(ButtonStyle.Primary, tint).container)
        assertEquals(restingTint(tint), tvButtonColors(ButtonStyle.Primary, tint).container)
    }
}
