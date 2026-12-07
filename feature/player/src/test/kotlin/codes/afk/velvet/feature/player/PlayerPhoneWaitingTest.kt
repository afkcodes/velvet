package codes.afk.velvet.feature.player

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneLandscapeScreenshotTest
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The phone says the film is getting ready or buffering whatever is shown, as the TV does: with its controls up, play's
 * place is the buffer's disc; with them away, the disc stands in the middle. Where no start screen covers it (the start
 * screen says it itself), "getting ready" is the disc's ring turning, as there is nothing to count yet.
 */
class PlayerPhoneWaitingTest : PhoneLandscapeScreenshotTest() {
    private fun show(state: PlayerUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, phoneLive(), NoActions, SampleLevels) }
        }
        compose.waitForIdle()
    }

    @Test
    fun withTheControlsUpBufferingTakesPlaysPlace() {
        show(PhoneSamples.bufferingWithControls)

        compose.onNodeWithTagExists("player:waiting")
    }

    @Test
    fun withTheControlsUpGettingReadyTakesPlaysPlace() {
        show(PhoneSamples.playing.copy(playback = PlaybackUi.Preparing))

        compose.onNodeWithTagExists("player:waiting")
    }

    @Test
    fun withTheControlsUpAStartWithNoStartScreenTakesPlaysPlace() {
        show(PhoneSamples.playing.copy(playback = PlaybackUi.Starting(STARTED)))

        compose.onNodeWithTagExists("player:waiting")
    }

    @Test
    fun withTheControlsAwayGettingReadyHasItsDiscInTheMiddle() {
        show(PhoneSamples.playing.copy(playback = PlaybackUi.Preparing, controlsVisible = false))

        compose.onNodeWithTagExists("player:buffering")
    }

    @Test
    fun withTheControlsAwayBufferingHasItsDiscInTheMiddle() {
        show(PhoneSamples.buffering)

        compose.onNodeWithTagExists("player:buffering")
    }

    private companion object {
        const val STARTED = 12
    }
}

/** The same held upright: the transport stands about the film's middle, and play's place shows the wait there too. */
@Config(qualifiers = "w393dp-h873dp-port-440dpi")
class PlayerPhoneUprightWaitingTest : ScreenshotTest() {
    private fun show(state: PlayerUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, phoneLive(), NoActions, SampleLevels) }
        }
        compose.waitForIdle()
    }

    @Test
    fun withTheControlsUpBufferingTakesPlaysPlace() {
        show(PhoneSamples.bufferingWithControls)

        compose.onNodeWithTagExists("player:waiting")
    }

    @Test
    fun withTheControlsUpGettingReadyTakesPlaysPlace() {
        show(PhoneSamples.playing.copy(playback = PlaybackUi.Preparing))

        compose.onNodeWithTagExists("player:waiting")
    }
}

/** The node tagged [tag] is there, inside a control's merged semantics or not. */
private fun ComposeContentTestRule.onNodeWithTagExists(tag: String) {
    onNode(hasTestTag(tag), useUnmergedTree = true).assertExists()
}
