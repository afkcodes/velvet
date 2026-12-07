package codes.afk.velvet.core.designsystem.tv

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.preview.TvCardsSample
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.testing.TvScreenshotTest
import org.junit.Test

/**
 * The two sample rows in the one card focus (ADR 0020, amended 2026-12-07: 1.08, no ring, the card's own light behind
 * it), at rest, focused mid-row, after a press to the right, and on a wide card.
 */
@OptIn(ExperimentalTestApi::class)
class TvRowScreenshotTest : TvScreenshotTest() {
    private fun show() {
        compose.setContent { PreviewSurface(FormFactor.Tv) { TvCardsSample() } }
        compose.waitForIdle()
    }

    private fun focus(description: String) {
        compose.onNodeWithContentDescription(description).requestFocus()
        compose.waitForIdle()
    }

    @Test
    fun rest() {
        show()
        capture("tv-row-projector-rest")
    }

    @Test
    fun focusedMidRow() {
        show()
        focus("Poster 3")
        capture("tv-row-projector-focused")
    }

    @Test
    fun afterARightPress() {
        show()
        focus("Poster 2")
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        capture("tv-row-projector-moved-right")
    }

    @Test
    fun wideCardFocused() {
        show()
        focus("Episode 1")
        capture("tv-row-projector-wide-focused")
    }
}
