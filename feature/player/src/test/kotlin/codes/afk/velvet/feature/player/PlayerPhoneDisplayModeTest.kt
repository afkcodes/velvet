package codes.afk.velvet.feature.player

import android.view.Display
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.report
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDisplayManager
import org.robolectric.shadows.ShadowDisplayManager.ModeBuilder

/**
 * The phone's player asks for no display mode, as other apps don't: Media3 tells the video's surface the film's rate,
 * and the phone's own policy idles the display there and goes faster while the controls draw. Holding the mode, as the
 * TV does, pinned the motorola signature at 24 Hz for a 23.976 film, so the controls, the sheets and a scrub drew at 24
 * fps too; that phone caps a fullscreen video at 60 Hz, so no faster multiple helps (measured 2026-12-29).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
internal class PlayerPhoneDisplayModeTest : PlayerViewModelTestBase() {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a film known to be 23_976 fps leaves the display mode to the phone`() {
        // The motorola signature's modes: 120, 165, 90, 60, 30 and 24 Hz, one size.
        ShadowDisplayManager.setSupportedModes(
            Display.DEFAULT_DISPLAY,
            mode(1, 120.00001f),
            mode(2, 165f),
            mode(3, 90f),
            mode(4, 60.000004f),
            mode(5, 30.000002f),
            mode(6, 24.000002f),
        )
        choose()
        val model = viewModel()
        val navigation = PlayerNavigation(onBack = {}, onChooseAnother = {})
        compose.setContent { VelvetTheme(FormFactor.Phone) { PlayerPhone(request, navigation, viewModel = model) } }
        compose.runOnIdle { controller.report(diagnostics) } // 23.976 fps
        compose.waitForIdle()

        assertEquals("the frame is known", VideoFrame(23.976f, 3840, 2160), model.state.value.videoFrame)
        assertEquals("no mode asked for", 0, compose.activity.window.attributes.preferredDisplayModeId)
    }

    private fun mode(id: Int, rate: Float) =
        ModeBuilder.modeBuilder(id).setWidth(PANEL_WIDTH).setHeight(PANEL_HEIGHT).setRefreshRate(rate).build()

    private companion object {
        const val PANEL_WIDTH = 1264
        const val PANEL_HEIGHT = 2780
    }
}
