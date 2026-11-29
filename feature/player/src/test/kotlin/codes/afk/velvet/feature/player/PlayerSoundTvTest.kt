package codes.afk.velvet.feature.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Night mode and dialogue boost in the TV's audio panel, with the remote only: Down from the tracks reaches them, OK
 * turns one and focus stays on it, and with the sound passed through OK does nothing and a line says why.
 */
@OptIn(ExperimentalTestApi::class)
class PlayerSoundTvTest : TvScreenshotTest() {
    private val recorder = RecordingActions()
    private var state by mutableStateOf(PlayerSamples.audioPanel)

    private fun show(shown: PlayerUiState) {
        state = shown
        compose.setContent { VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, PreviewLive(), recorder.actions) } }
        compose.waitForIdle()
    }

    private fun press(key: Key, times: Int = 1) {
        repeat(times) { compose.onRoot().performKeyInput { pressKey(key) } }
        compose.waitForIdle()
    }

    private fun switchIn(tag: String) =
        compose.onNode(isToggleable() and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)

    @Test
    fun theSwitchesStandUnderTheTracksAndDownReachesThem() {
        show(PlayerSamples.audioPanel)

        compose.onNodeWithTag("panel:1-0").assertIsFocused()
        press(Key.DirectionDown, times = 3)
        compose.onNodeWithTag("panel:night-mode").assertIsFocused()
        switchIn("panel:night-mode").assertIsOff()
        press(Key.DirectionDown)
        compose.onNodeWithTag("panel:dialogue-boost").assertIsFocused()
        capture("tv-player-audio-sound-off")
    }

    @Test
    fun okTurnsTheSwitchFocusedAndFocusStaysOnIt() {
        show(PlayerSamples.audioPanel)
        press(Key.DirectionDown, times = 3)

        press(Key.DirectionCenter)
        assertEquals(listOf("nightMode(true)"), recorder.calls)
        state = state.copy(sound = state.sound.copy(nightMode = true))
        compose.waitForIdle()

        compose.onNodeWithTag("panel:night-mode").assertIsFocused()
        switchIn("panel:night-mode").assertIsOn()
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        assertEquals(listOf("nightMode(true)", "dialogueBoost(true)"), recorder.calls)
    }

    @Test
    fun bothOn() {
        show(PlayerSamples.audioPanelSoundOn)
        press(Key.DirectionDown, times = 3)

        switchIn("panel:night-mode").assertIsOn()
        switchIn("panel:dialogue-boost").assertIsOn()
        capture("tv-player-audio-sound-on")
    }

    @Test
    fun theProfileBuildsListeningTestIsAThirdRowThatOkTurns() {
        show(PlayerSamples.audioPanelListeningTest)
        press(Key.DirectionDown, times = 5)

        compose.onNodeWithTag("panel:listening-test").assertIsFocused()
        switchIn("panel:listening-test").assertIsOn()
        capture("tv-player-audio-listening-test")
        press(Key.DirectionCenter)
        assertEquals(listOf("handToSystem(false)"), recorder.calls)
        compose.onNodeWithTag("panel:listening-test").assertIsFocused()
    }

    @Test
    fun withTheSoundPassedThroughOkDoesNothingAndTheLineSayingWhyIsInView() {
        show(PlayerSamples.audioPanelPassedThrough)
        press(Key.DirectionDown, times = 4)

        compose.onNodeWithTag("panel:dialogue-boost").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(emptyList<String>(), recorder.calls)
        compose.onNodeWithTag("panel:sound-passed-through").assertIsDisplayed()
        capture("tv-player-audio-passed-through")
    }
}
