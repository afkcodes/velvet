package codes.afk.velvet.core.designsystem.tv

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.preview.SampleTints
import codes.afk.velvet.core.designsystem.preview.TvButtonsSample
import codes.afk.velvet.core.designsystem.support.TvScreenshotTest
import codes.afk.velvet.core.designsystem.theme.FormFactor
import org.junit.Test

class TvButtonsScreenshotTest : TvScreenshotTest() {
    private fun show() {
        compose.setContent { PreviewSurface(FormFactor.Tv, tint = SampleTints[0]) { TvButtonsSample() } }
    }

    private fun focus(tag: String) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.waitForIdle()
    }

    @Test
    fun rest() {
        show()
        capture("tv-buttons-rest")
    }

    @Test
    fun primaryFocused() {
        show()
        focus("button:play")
        capture("tv-buttons-primary-focused")
    }

    @Test
    fun secondaryFocused() {
        show()
        focus("button:streams")
        capture("tv-buttons-secondary-focused")
    }

    @Test
    fun circleIconFocused() {
        show()
        focus("button:add")
        capture("tv-buttons-circle-focused")
    }
}
