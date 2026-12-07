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

@OptIn(ExperimentalTestApi::class)
class TvCardsScreenshotTest : TvScreenshotTest() {
    private fun show() {
        compose.setContent { PreviewSurface(FormFactor.Tv) { TvCardsSample() } }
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

    /**
     * Part way into focus: the card growing, its light starting (no glint since ADR 0020, no ring since 2026-12-07).
     */
    @Test
    fun midArrival() {
        show()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Poster 2").requestFocus()
        compose.mainClock.advanceTimeBy(MID_ARRIVAL_MILLIS)
        capture("tv-cards-arriving")
    }

    private companion object {
        /** The spring is most of the way up; the light, 50 ms late, about a quarter in. */
        const val MID_ARRIVAL_MILLIS = 200L
    }
}
