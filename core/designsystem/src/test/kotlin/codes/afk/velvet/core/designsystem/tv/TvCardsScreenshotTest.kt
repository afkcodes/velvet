package codes.afk.velvet.core.designsystem.tv

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.preview.SampleTints
import codes.afk.velvet.core.designsystem.preview.TvCardsSample
import codes.afk.velvet.core.designsystem.support.TvScreenshotTest
import codes.afk.velvet.core.designsystem.theme.FormFactor
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class TvCardsScreenshotTest : TvScreenshotTest() {
    private fun show() {
        compose.setContent { PreviewSurface(FormFactor.Tv, tint = SampleTints[0]) { TvCardsSample() } }
    }

    private fun focus(description: String) {
        compose.onNodeWithContentDescription(description).requestFocus()
        compose.waitForIdle()
    }

    @Test
    fun rest() {
        show()
        capture("tv-cards-rest")
    }

    @Test
    fun pinnedPosterFocused() {
        show()
        focus("Poster 0")
        capture("tv-cards-poster-pinned-focused")
    }

    @Test
    fun posterFocused() {
        show()
        focus("Poster 2")
        capture("tv-cards-poster-focused")
    }

    @Test
    fun focusMovedRight() {
        show()
        focus("Poster 1")
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        capture("tv-cards-poster-moved-right")
    }

    @Test
    fun wideCardFocused() {
        show()
        focus("Episode 1")
        capture("tv-cards-wide-focused")
    }

    @Test
    fun glintSweepsOnArrival() {
        show()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Poster 2").requestFocus()
        compose.mainClock.advanceTimeBy(GLINT_MID_SWEEP_MILLIS)
        capture("tv-cards-glint")
    }

    private companion object {
        /** 140 ms of delay, then the front-loaded sweep is about half way across. */
        const val GLINT_MID_SWEEP_MILLIS = 330L
    }
}
