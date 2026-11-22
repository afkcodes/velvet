package codes.afk.velvet.feature.player

import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneLandscapeScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Test

/** Every state of the player on the phone turned on its side (915 x 412 dp). */
class PlayerPhoneScreenshotTest : PhoneLandscapeScreenshotTest() {
    private fun show(state: PlayerUiState, live: PreviewLive = PreviewLive()) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, live, NoActions, SampleLevels) }
        }
        compose.waitForIdle()
    }

    @Test
    fun controlsShownWhilePlaying() {
        show(PlayerSamples.playing)
        capture("phone-player-controls")
    }

    @Test
    fun controlsShownWhilePaused() {
        show(PlayerSamples.paused)
        capture("phone-player-paused")
    }

    @Test
    fun subtitleOverTheVideoWithControlsHidden() {
        show(PlayerSamples.withSubtitles, PreviewLive(cue = PlayerSamples.cue))
        capture("phone-player-subtitles")
    }

    @Test
    fun bufferingWithItsPercentage() {
        show(PlayerSamples.buffering)
        capture("phone-player-buffering")
    }

    @Test
    fun bufferingWithTheControlsHidden() {
        show(PlayerSamples.bufferingHidden)
        capture("phone-player-buffering-hidden")
    }

    @Test
    fun networkErrorOffersToTryAgain() {
        show(PlayerSamples.network)
        capture("phone-player-error-network")
    }

    @Test
    fun releaseGoneOffersAnotherRelease() {
        show(PlayerSamples.sourceGone)
        capture("phone-player-error-source")
    }

    @Test
    fun audioPanel() {
        show(PlayerSamples.audioPanel)
        capture("phone-player-audio-panel")
    }

    @Test
    fun subtitlesPanel() {
        show(PlayerSamples.subtitlesPanel)
        capture("phone-player-subtitles-panel")
    }

    @Test
    fun menuPanel() {
        show(PlayerSamples.menuPanel)
        capture("phone-player-menu-panel")
    }

    @Test
    fun statsOverlay() {
        show(PlayerSamples.statsOverlay)
        capture("phone-player-stats")
    }

    @Test
    fun lockedShowsNothingOverTheVideo() {
        show(PlayerSamples.locked)
        capture("phone-player-locked")
    }

    @Test
    fun resumedStartOffersToStartOver() {
        show(PlayerSamples.resumed)
        capture("phone-player-resumed")
    }
}

/** The player on TV (960 x 540 dp). */
class PlayerTvScreenshotTest : TvScreenshotTest() {
    private fun show(state: PlayerUiState, live: PreviewLive = PreviewLive()) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, live, NoActions) } }
        compose.waitForIdle()
    }

    @Test
    fun controlsShownWithPlayFocused() {
        show(PlayerSamples.playing)
        capture("tv-player-controls")
    }

    @Test
    fun subtitleOverTheVideoWithControlsHidden() {
        show(PlayerSamples.withSubtitles, PreviewLive(cue = PlayerSamples.cue))
        capture("tv-player-subtitles")
    }

    @Test
    fun buffering() {
        show(PlayerSamples.buffering)
        capture("tv-player-buffering")
    }

    @Test
    fun networkErrorWithTryAgainFocused() {
        show(PlayerSamples.network)
        capture("tv-player-error")
    }

    @Test
    fun subtitlesPanelWithTheCurrentChoiceFocused() {
        show(PlayerSamples.subtitlesPanel)
        capture("tv-player-subtitles-panel")
    }

    @Test
    fun statsOverlay() {
        show(PlayerSamples.statsOverlay)
        capture("tv-player-stats")
    }
}
