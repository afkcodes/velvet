package codes.afk.velvet.feature.settings

import android.view.View
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.FrameCost
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.frameCost
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.settings.backup.ui.tv.BackupTvScreen
import codes.afk.velvet.feature.settings.ui.tv.SettingsTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * What a frame of Settings on TV asks of the GPU of a television below Android 12, at 1920 x 1080: Hanji's page is
 * flat, so the paper is the frame's clear and what stands on it (the sections, the rows, the papers' small previews,
 * the swatches) is a part of the screen, painted once; no buffer is made, at rest or with focus moving through the
 * pane.
 */
@OptIn(ExperimentalTestApi::class)
@Config(sdk = [28])
class SettingsTvFrameCostTest : TvScreenshotTest() {
    private lateinit var view: View

    private fun show() {
        compose.setContent {
            view = LocalView.current
            VelvetTheme(FormFactor.Tv) {
                SettingsTvScreen(SettingsSamples.default, persistentListOf(TopDestination.Home), RecordingActions(), {})
            }
        }
        compose.waitForIdle()
    }

    private fun key(key: Key) {
        compose.onNodeWithTag("screen:settings").performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** The whole window's frame: its background and the screen over it. */
    private fun frame(): FrameCost = compose.runOnUiThread { view.rootView.frameCost() }

    @Test
    fun theRowsPaintLittleOverThePaper() {
        show()
        key(Key.DirectionRight)
        val cost = frame()
        println("Settings on TV, a row in focus: $cost")
        assertEquals("only the paper covers the screen: $cost", 0, cost.fullScreenDraws)
        assertTrue("$cost", cost.screens <= ROWS_SCREENS)
        assertEquals("$cost", 0, cost.layers)
    }

    @Test
    fun appearanceWithAPaperInFocusMakesNoBuffer() {
        show()
        repeat(APPEARANCE) { key(Key.DirectionDown) }
        key(Key.DirectionRight)
        val cost = frame()
        println("Settings on TV, Appearance, a paper in focus: $cost")
        assertEquals("$cost", 0, cost.fullScreenDraws)
        assertTrue("$cost", cost.screens <= APPEARANCE_SCREENS)
        assertEquals("$cost", 0, cost.fullScreenLayers)
    }

    @Test
    fun theBackupPagePaintsLittleOverThePaper() {
        compose.setContent {
            view = LocalView.current
            VelvetTheme(FormFactor.Tv) { BackupTvScreen(BackupSamples.made, RecordingBackupActions()) }
        }
        compose.waitForIdle()
        val cost = frame()
        println("Backup on TV, Create in focus: $cost")
        assertEquals("only the paper covers the screen: $cost", 0, cost.fullScreenDraws)
        assertTrue("$cost", cost.screens <= ROWS_SCREENS)
        assertEquals("$cost", 0, cost.layers)
    }

    private companion object {
        const val APPEARANCE = 3

        /**
         * The sections, the rows' hairlines and a focused row's fill: a fifth of the screen (.18 measured), over the
         * clear.
         */
        const val ROWS_SCREENS = .25f

        /**
         * The three cards with their live previews and the twelve swatches, each fill and edge counted whole (an edge
         * is a stroke, its pixels far fewer): under a screen (.87 measured, 2026-12-07), over the clear.
         */
        const val APPEARANCE_SCREENS = .9f
    }
}
