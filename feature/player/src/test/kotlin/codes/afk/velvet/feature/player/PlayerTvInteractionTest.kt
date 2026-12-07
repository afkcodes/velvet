package codes.afk.velvet.feature.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The player on TV driven with the remote: key events only, never touch. */
@OptIn(ExperimentalTestApi::class)
class PlayerTvInteractionTest : TvScreenshotTest() {
    private val recorder = RecordingActions()

    private fun show(state: PlayerUiState) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, PreviewLive(), recorder.actions) } }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun withTheControlsShownFocusIsOnPlayAndTheArrowsMoveBetweenTheButtons() {
        show(PlayerSamples.playing)

        compose.onNodeWithTag("player:play-pause").assertIsFocused()
        press(Key.DirectionRight)
        compose.onNodeWithTag("player:seek-forward").assertIsFocused()
        compose.onNodeWithTag("player:play-pause").assertIsNotFocused()
        press(Key.DirectionCenter)
        assertTrue(recorder.calls.contains("seekBy(10000)"))
    }

    @Test
    fun withTheControlsShownEveryKeyKeepsThemUp() {
        show(PlayerSamples.playing)

        press(Key.DirectionRight)

        assertTrue(recorder.calls.contains("interaction"))
    }

    @Test
    fun withTheControlsHiddenLeftAndRightSeek() {
        show(PlayerSamples.withSubtitles)

        press(Key.DirectionRight)
        press(Key.DirectionLeft)

        assertEquals(
            listOf("seekBy(10000)", "interaction", "seekBy(-10000)", "interaction"),
            recorder.calls,
        )
    }

    @Test
    fun withTheControlsHiddenOkPlaysAndPauses() {
        show(PlayerSamples.withSubtitles)

        press(Key.DirectionCenter)

        assertEquals(listOf("togglePlayPause", "interaction"), recorder.calls)
    }

    @Test
    fun withTheControlsHiddenAnyOtherKeyShowsThem() {
        show(PlayerSamples.withSubtitles)

        press(Key.DirectionDown)

        assertEquals(listOf("interaction"), recorder.calls)
    }

    @Test
    fun theMediaKeysWorkWhateverIsShown() {
        show(PlayerSamples.playing)

        press(Key.MediaPlayPause)
        press(Key.MediaFastForward)

        assertTrue(recorder.calls.containsAll(listOf("togglePlayPause", "seekBy(10000)")))
    }

    /** Moves focus to the button with [tag] and presses OK, as the remote does. */
    private fun choose(tag: String) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.waitForIdle()
        press(Key.DirectionCenter)
    }

    @Test
    fun theSubtitleAudioInfoAndSourcesButtonsDoTheirThing() {
        show(PlayerSamples.playing)

        choose("player:open-subtitles")
        choose("player:open-audio")
        choose("player:info")
        choose("player:open-sources")

        assertEquals(
            listOf("open(Subtitles)", "open(Audio)", "stats", "open(Sources)"),
            recorder.calls.filterNot { it == "interaction" },
        )
    }

    @Test
    fun anOpenPanelHasFocusOnItsCurrentChoiceAndOkChoosesTheNext() {
        show(PlayerSamples.subtitlesPanel)

        compose.onNodeWithTag("panel:off").assertIsFocused()
        press(Key.DirectionDown)
        compose.onNodeWithTag("panel:2-0").assertIsFocused()
        press(Key.DirectionCenter)

        assertEquals(listOf("subtitle(2, 0)"), recorder.calls)
    }

    @Test
    fun anErrorTakesFocusOnTryAgain() {
        show(PlayerSamples.network)

        compose.onNodeWithTag("player:retry").assertIsFocused()
        press(Key.DirectionCenter)

        assertTrue(recorder.calls.contains("retry"))
    }

    @Test
    fun theStepDownOfferIsReachedWithUpFromPlayOverTheSeekBarAndOkTakesIt() {
        show(PlayerSamples.stepDownOffer)

        compose.onNodeWithTag("player:play-pause").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("player:scrub").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("player:step-down").assertIsFocused()
        press(Key.DirectionCenter)

        assertTrue(recorder.calls.contains("stepDown"))
    }

    @Test
    fun theStepDownOfferIsReachedWithUpFromTheTrackButtonsOverTheSeekBarAndDownGoesBack() {
        show(PlayerSamples.stepDownOffer)

        compose.onNodeWithTag("player:open-subtitles").requestFocus()
        compose.waitForIdle()
        press(Key.DirectionUp)
        compose.onNodeWithTag("player:scrub").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("player:step-down").assertIsFocused()
        press(Key.DirectionDown)

        compose.onNodeWithTag("player:step-down").assertIsNotFocused()
    }

    @Test
    fun theNoticeThatThePlayerSteppedDownTakesNoFocus() {
        show(PlayerSamples.steppedDown.copy(controlsVisible = true))

        press(Key.DirectionUp)
        press(Key.DirectionUp)

        // Up from the buttons stops at the seek bar: the notice over it is not a place focus goes.
        compose.onNodeWithTag("player:scrub").assertIsFocused()
    }

    @Test
    fun aLinkThatIsGoneTakesFocusOnAnotherRelease() {
        show(PlayerSamples.sourceGone)

        compose.onNodeWithTag("player:another").assertIsFocused()
    }
}
