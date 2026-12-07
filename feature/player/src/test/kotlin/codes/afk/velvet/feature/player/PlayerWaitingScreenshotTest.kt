package codes.afk.velvet.feature.player

import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.TestCard
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The TV getting ready and buffering, Ink, over a dark film and a white frame: with the controls up Play wears the ring
 * ("Getting ready" stays in the middle while the release is resolved); with them away the middle says it.
 */
class PlayerTvWaitingScreenshotTest : TvScreenshotTest() {
    private fun show(state: PlayerUiState, card: TestCard? = null) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, PreviewLive(card = card), NoActions) }
        }
        compose.waitForIdle()
    }

    @Test
    fun bufferingWithTheControlsUpOverAWhiteFrame() {
        show(PlayerSamples.buffering, TestCard.White)
        capture("tv-player-buffering-white")
    }

    @Test
    fun bufferingWithTheControlsAway() {
        show(PlayerSamples.bufferingHidden)
        capture("tv-player-buffering-away")
    }

    @Test
    fun bufferingWithTheControlsAwayOverAWhiteFrame() {
        show(PlayerSamples.bufferingHidden, TestCard.White)
        capture("tv-player-buffering-away-white")
    }

    @Test
    fun gettingReadyWithTheControlsUp() {
        show(PlayerSamples.playing.copy(playback = PlaybackUi.Preparing))
        capture("tv-player-preparing")
    }

    @Test
    fun gettingReadyWithTheControlsUpOverAWhiteFrame() {
        show(PlayerSamples.playing.copy(playback = PlaybackUi.Preparing), TestCard.White)
        capture("tv-player-preparing-white")
    }

    @Test
    fun gettingReadyWithTheControlsAway() {
        show(PlayerSamples.preparing)
        capture("tv-player-preparing-away")
    }
}

/**
 * The same on the phone held sideways (the POCO on its side): play's place with the controls up, the middle without.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerPhoneWaitingScreenshotTest : ScreenshotTest() {
    @Before
    fun art() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
    }

    private fun show(state: PlayerUiState, card: TestCard? = null) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, phoneLive(card = card), NoActions, SampleLevels) }
        }
        compose.waitForIdle()
    }

    @Test
    fun bufferingWithTheControlsUpOverAWhiteFrame() {
        show(PhoneSamples.bufferingWithControls, TestCard.White)
        capture("phone-player-buffering-controls-white")
    }

    @Test
    fun bufferingWithTheControlsAwayOverAWhiteFrame() {
        show(PhoneSamples.buffering, TestCard.White)
        capture("phone-player-buffer-white")
    }

    @Test
    fun gettingReadyWithTheControlsUp() {
        show(PhoneSamples.playing.copy(playback = PlaybackUi.Preparing))
        capture("phone-player-preparing-controls")
    }

    @Test
    fun gettingReadyWithTheControlsAway() {
        show(PhoneSamples.playing.copy(playback = PlaybackUi.Preparing, controlsVisible = false))
        capture("phone-player-preparing")
    }
}

/** And held upright, where the transport stands about the film's middle. */
@Config(qualifiers = "w393dp-h873dp-port-440dpi")
class PlayerPhoneUprightWaitingScreenshotTest : ScreenshotTest() {
    @Before
    fun art() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
    }

    private fun show(state: PlayerUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, phoneLive(), NoActions, SampleLevels) }
        }
        compose.waitForIdle()
    }

    @Test
    fun bufferingWithTheControlsUp() {
        show(PhoneSamples.bufferingWithControls)
        capture("phone-upright-buffering-controls")
    }

    @Test
    fun gettingReadyWithTheControlsUp() {
        show(PhoneSamples.playing.copy(playback = PlaybackUi.Preparing))
        capture("phone-upright-preparing-controls")
    }
}
