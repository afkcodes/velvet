package codes.afk.velvet.feature.setup

import android.view.View
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.FrameCost
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.frameCost
import codes.afk.velvet.feature.setup.preview.SetupSamples
import codes.afk.velvet.feature.setup.ui.SetupTvScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * What a frame of first run on TV asks of the GPU of a television below Android 12, at 1920 x 1080: Hanji's page is
 * flat, so the paper is the frame's clear and what stands on it (the field, the buttons, the rows) is a small part of
 * the screen, painted once; no buffer is made, at rest or with focus on a control.
 */
@OptIn(ExperimentalTestApi::class)
@Config(sdk = [28])
class SetupTvFrameCostTest : TvScreenshotTest() {
    private lateinit var view: View

    private fun show(state: SetupUiState) {
        compose.setContent {
            view = LocalView.current
            VelvetTheme(FormFactor.Tv) { SetupTvScreen(state, {}, {}, {}, {}, onOpenSettings = {}, onRestore = {}) }
        }
        compose.waitForIdle()
    }

    /** The whole window's frame: its background and the screen over it. */
    private fun frame(): FrameCost = compose.runOnUiThread { view.rootView.frameCost() }

    @Test
    fun theFirstRunPaintsLittleOverThePaper() {
        show(SetupSamples.empty)
        val cost = frame()
        println("Setup on TV at rest: $cost")
        assertEquals("only the paper covers the screen: $cost", 0, cost.fullScreenDraws)
        assertTrue("$cost", cost.screens <= AT_REST_SCREENS)
        assertEquals("$cost", 0, cost.layers)
    }

    @Test
    fun focusOnAButtonMakesNoBuffer() {
        show(SetupSamples.addedTwo)
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.waitForIdle()
        val cost = frame()
        println("Setup on TV, Add in focus: $cost")
        assertEquals("$cost", 0, cost.fullScreenDraws)
        assertTrue("$cost", cost.screens <= AT_REST_SCREENS)
        assertEquals("$cost", 0, cost.fullScreenLayers)
    }

    private companion object {
        /**
         * The field, the buttons and the rows, each fill and edge counted whole: under a third of the screen (.22
         * measured at rest, 2026-12-07), over the paper's clear.
         */
        const val AT_REST_SCREENS = .3f
    }
}
