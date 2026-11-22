package codes.afk.velvet.core.designsystem.tv

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.preview.TvControlsSample
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.testing.TvScreenshotTest
import org.junit.Test

/** The TV's buttons and pills at rest and with focus (scale 1.07 and a soft shadow, never a border). */
@OptIn(ExperimentalTestApi::class)
class TvControlsScreenshotTest : TvScreenshotTest() {
    private fun show() {
        compose.setContent { PreviewSurface(FormFactor.Tv) { TvControlsSample() } }
    }

    private fun focus(tag: String) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.waitForIdle()
    }

    @Test
    fun rest() {
        show()
        capture("tv-controls-rest")
    }

    @Test
    fun primaryFocused() {
        show()
        focus("button:play")
        capture("tv-controls-primary-focused")
    }

    @Test
    fun twoLinePrimaryFocused() {
        show()
        focus("button:resume")
        capture("tv-controls-two-line-focused")
    }

    @Test
    fun secondaryFocused() {
        show()
        focus("button:watchlist")
        capture("tv-controls-secondary-focused")
    }

    @Test
    fun iconButtonFocused() {
        show()
        focus("button:icon")
        capture("tv-controls-icon-focused")
    }

    @Test
    fun roundButtonFocused() {
        show()
        focus("button:round")
        capture("tv-controls-round-focused")
    }

    @Test
    fun pillFocused() {
        show()
        focus("pill:off")
        capture("tv-controls-pill-focused")
    }
}
