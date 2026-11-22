package codes.afk.velvet.core.designsystem.focus

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.preview.TvCardsSample
import codes.afk.velvet.core.designsystem.support.TvScreenshotTest
import codes.afk.velvet.core.designsystem.support.centerPx
import codes.afk.velvet.core.designsystem.support.pixels
import codes.afk.velvet.core.designsystem.theme.FormFactor
import org.junit.Assert.assertEquals
import org.junit.Test

/** Loupe on a screen of two rows: the row nobody is in steps back to 62% while a card in the other row has focus. */
@OptIn(ExperimentalTestApi::class)
class LoupeRowsTest : TvScreenshotTest() {
    private fun card(description: String) = compose.onNodeWithContentDescription(description)

    private fun brightnessOf(description: String): Float =
        card(description).centerPx().let { (x, y) -> pixels().brightness(x, y) }

    @Test
    fun theRowWithoutFocusStepsBackWhileACardInTheOtherRowIsFocused() {
        compose.setContent { PreviewSurface(FormFactor.Tv, focusStyle = LoupeFocusStyle) { TvCardsSample() } }
        compose.waitForIdle()
        val litPoster = brightnessOf("Poster 0")
        val litEpisode = brightnessOf("Episode 3")
        card("Episode 1").requestFocus()
        compose.waitForIdle()
        assertEquals("the other row", litPoster * 0.62f, brightnessOf("Poster 0"), 0.02f)
        card("Poster 5").requestFocus()
        compose.waitForIdle()
        assertEquals("a far card of the focused row", litPoster * 0.62f, brightnessOf("Poster 0"), 0.02f)
        assertEquals("the row focus left", litEpisode * 0.62f, brightnessOf("Episode 3"), 0.02f)
    }
}
