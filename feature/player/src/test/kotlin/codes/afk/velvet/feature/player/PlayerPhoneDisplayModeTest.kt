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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDisplayManager
import org.robolectric.shadows.ShadowDisplayManager.ModeBuilder

/**
 * The phone's player holds the display at the film's rate only while Velvet draws nothing over the film, and gives it
 * back to the phone while anything is up: other apps' controls run at the phone's own rate, and so do Velvet's while
 * they are used. Measured on the motorola signature (2026-12-29), which caps a fullscreen video at 60 Hz: with no mode
 * asked for a 23.976 film sat at 60 Hz, 3:2, the whole film; with its 24 Hz mode asked for every frame was even, but
 * the controls drew at 24 fps too.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
internal class PlayerPhoneDisplayModeTest : PlayerViewModelTestBase() {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var model: PlayerViewModel
    private var open by mutableStateOf(true)

    private val modeAsked
        get() = compose.activity.window.attributes.preferredDisplayModeId

    @After
    fun leave() {
        store.clear()
    }

    /** A 23.976 film plays on the motorola signature's modes, its frame rate known, with the controls up. */
    private fun watch() {
        // 120, 165, 90, 60, 30 and 24 Hz, one size.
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
        model = viewModel()
        val navigation = PlayerNavigation(onBack = {}, onChooseAnother = {})
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { if (open) PlayerPhone(request, navigation, viewModel = model) }
        }
        compose.runOnIdle {
            playing()
            controller.report(diagnostics) // 23.976 fps
        }
        compose.waitForIdle()
    }

    /** Does [action] as the viewer would, and lets what it shows or puts away come or go in full. */
    private fun viewer(action: ControlsModel.() -> Unit) {
        compose.runOnIdle { model.controls.action() }
        compose.waitForIdle()
    }

    @Test
    fun `the film alone holds the 24 Hz mode`() {
        watch()
        viewer { onToggleControls() }

        assertEquals("the 24 Hz mode, a near match one repeat in 42 s", 6, modeAsked)
    }

    @Test
    fun `the controls coming up give the display back to the phone`() {
        watch()
        viewer { onToggleControls() }
        viewer { onToggleControls() }

        assertEquals(0, modeAsked)
    }

    @Test
    fun `the controls going hold the mode again once they have faded`() {
        watch()
        assertEquals("the controls are up", 0, modeAsked)

        compose.mainClock.autoAdvance = false
        compose.runOnIdle { model.controls.onToggleControls() }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        assertEquals("while they fade, at the phone's own rate", 0, modeAsked)

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(6, modeAsked)
    }

    @Test
    fun `a sheet with the controls away gives the display back, and its going holds the mode again`() {
        watch()
        viewer { onToggleControls() }
        viewer { onOpenPanel(PlayerPanel.Speed) }
        assertEquals(PlayerPanel.Speed, model.state.value.panel)
        assertEquals(0, modeAsked)

        viewer { onClosePanel() }
        viewer { onToggleControls() }
        assertEquals(6, modeAsked)
    }

    @Test
    fun `leaving the player gives the display back`() {
        watch()
        viewer { onToggleControls() }
        assertEquals(6, modeAsked)

        open = false
        compose.waitForIdle()

        assertEquals(0, modeAsked)
    }

    @Test
    fun `with frame rate matching off in Settings no mode is ever asked for`() {
        preferences.update { it.copy(playback = it.playback.copy(matchFrameRate = false)) }
        watch()
        assertEquals(0, modeAsked)

        viewer { onToggleControls() }

        assertEquals(0, modeAsked)
    }

    @Test
    fun `the picture-in-picture window gives the display back, as other apps share the screen`() {
        watch()
        viewer { onToggleControls() }
        viewer { onPictureInPicture(true) }

        assertEquals(0, modeAsked)
    }

    private fun mode(id: Int, rate: Float) =
        ModeBuilder.modeBuilder(id).setWidth(PANEL_WIDTH).setHeight(PANEL_HEIGHT).setRefreshRate(rate).build()

    private companion object {
        const val PANEL_WIDTH = 1264
        const val PANEL_HEIGHT = 2780
    }
}
