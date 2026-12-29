package codes.afk.velvet.feature.player

import android.view.Display
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
 * The phone's player holds the display at the film's own rate, as the TV's does: the lowest mode that is a whole
 * multiple of it. Measured on the motorola signature (2026-12-29), whose system caps a fullscreen video at 60 Hz and
 * otherwise moves the display between 24 and 60 Hz at every touch: asked for its 24 Hz mode, it stays there through
 * taps, the controls and a scrub, and a 23.976 film shows every frame for 41.7 ms. Asked for 120 Hz, it went to 60 and
 * stayed there, 3:2 the whole film.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
internal class PlayerPhoneDisplayModeTest : PlayerViewModelTestBase() {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val preferredModeId
        get() = compose.activity.window.attributes.preferredDisplayModeId

    @Test
    fun `a film asks for the lowest mode at a multiple of its rate, and leaving gives the display back`() {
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
        var open by mutableStateOf(true)
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { if (open) PlayerPhone(request, navigation, viewModel = model) }
        }
        compose.runOnIdle { controller.report(diagnostics) } // 23.976 fps
        compose.waitForIdle()
        assertEquals("the 24 Hz mode, a near match one repeat in 42 s", 6, preferredModeId)

        open = false
        compose.waitForIdle()
        assertEquals(0, preferredModeId)
    }

    private fun mode(id: Int, rate: Float) =
        ModeBuilder.modeBuilder(id).setWidth(PANEL_WIDTH).setHeight(PANEL_HEIGHT).setRefreshRate(rate).build()

    private companion object {
        const val PANEL_WIDTH = 1264
        const val PANEL_HEIGHT = 2780
    }
}
