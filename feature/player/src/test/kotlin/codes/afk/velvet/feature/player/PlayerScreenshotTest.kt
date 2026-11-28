package codes.afk.velvet.feature.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.BoxDarkness
import codes.afk.velvet.core.model.SubtitleColor
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleHeight
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.ScopeInSixteenNine
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Every state of the player on the phone, at the size its mock is drawn for: the POCO turned on its side (873 x 393 dp
 * at 2.75x, the bars hidden as the player hides them). Glass is live, as on the POCO, over a made-up film.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerPhoneScreenshotTest : ScreenshotTest() {
    @Before
    fun glassAndArt() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
    }

    private fun show(state: PlayerUiState, live: PreviewLive = phoneLive()) {
        compose.setContent { VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, live, NoActions, SampleLevels) } }
        compose.waitForIdle()
    }

    @Test
    fun controls() {
        show(PhoneSamples.playing)
        capture("phone-player-controls")
    }

    @Test
    fun controlsWhilePaused() {
        show(PhoneSamples.paused)
        capture("phone-player-paused")
    }

    @Test
    fun controlsWhileTheFilmWaitsForData() {
        show(PhoneSamples.bufferingWithControls)
        capture("phone-player-buffering-controls")
    }

    @Test
    fun subtitlesAndAudioOnTheSheetCentredOverTheFilm() {
        show(PhoneSamples.tracksPanel)
        capture("phone-player-panel")
    }

    @Test
    fun subtitlesAndAudioOpenedFromAudioOpenAtTheAudio() {
        show(PhoneSamples.soundOn)
        capture("phone-player-panel-audio")
    }

    @Test
    fun episodes() {
        show(PhoneSamples.episodesPanel)
        capture("phone-player-episodes")
    }

    @Test
    fun speed() {
        show(PhoneSamples.speed)
        capture("phone-player-speed")
    }

    @Test
    fun pictureFit() {
        show(PhoneSamples.fit)
        capture("phone-player-fit")
    }

    @Test
    fun aScopeFilmStoredAtSixteenByNineFillsTheWidthWithItsBarsPastTheScreensEdges() {
        show(PhoneSamples.playing.copy(controlsVisible = false), phoneLive(bars = ScopeInSixteenNine))
        capture("phone-player-fit-bars-removed")
    }

    @Test
    fun more() {
        show(PhoneSamples.more)
        capture("phone-player-more")
    }

    @Test
    fun sleepTimer() {
        show(PhoneSamples.sleep)
        capture("phone-player-sleep")
    }

    @Test
    fun audioDelay() {
        show(PhoneSamples.audioDelay)
        capture("phone-player-audio-delay")
    }

    @Test
    fun aboutThisRelease() {
        show(PhoneSamples.about)
        capture("phone-player-about")
    }

    @Test
    fun aFewChaptersStandWholeOnTheSheet() {
        show(PhoneSamples.fewChapters)
        capture("phone-player-chapters-few")
    }

    @Test
    fun manyChaptersScrollOnTheSheetOpenedWithTheOnePlayingInTheMiddle() {
        show(PhoneSamples.manyChapters)
        capture("phone-player-chapters-many")
    }

    @Test
    fun starting() {
        show(PhoneSamples.starting)
        capture("phone-player-start")
    }

    @Test
    fun startingAFilm() {
        show(PhoneSamples.startingFilm)
        capture("phone-player-start-film")
    }

    @Test
    fun resume() {
        show(PhoneSamples.resume)
        capture("phone-player-resume")
    }

    @Test
    fun buffering() {
        show(PhoneSamples.buffering)
        capture("phone-player-buffer")
    }

    @Test
    fun aReleaseThatFailedWithTheNextOneReady() {
        show(PhoneSamples.failed)
        capture("phone-player-error")
    }

    @Test
    fun aDroppedConnectionOffersToTryAgain() {
        show(PhoneSamples.dropped)
        capture("phone-player-error-network")
    }

    @Test
    fun soundThatCantPlayHereIsSaidWithAnotherReleaseOnOffer() {
        show(PhoneSamples.noSound)
        capture("phone-player-no-sound")
    }

    @Test
    fun upNext() {
        show(PhoneSamples.upNext, phoneLive(inTheCredits = true))
        capture("phone-player-upnext")
    }

    @Test
    fun stillWatching() {
        show(PhoneSamples.stillWatching)
        capture("phone-player-still")
    }

    @Test
    fun skipIntro() {
        show(PhoneSamples.skipIntro)
        capture("phone-player-skip")
    }

    @Test
    fun skipRecap() {
        show(PhoneSamples.skipRecap)
        capture("phone-player-skip-recap")
    }

    @Test
    fun theNoticeThatThePlayerSteppedDownToKeepPlaying() {
        show(PhoneSamples.steppedDown)
        capture("phone-player-stepped-down")
    }

    @Test
    fun theStepDownOffered() {
        show(PhoneSamples.stepDownOffer)
        capture("phone-player-step-down-offer")
    }

    @Test
    fun inThePictureInPictureWindowOnlyTheFilmAndItsSubtitles() {
        show(PhoneSamples.pictureInPicture, phoneLive(PlayerSamples.cue))
        capture("phone-player-pip")
    }

    @Test
    fun locked() {
        show(PhoneSamples.locked)
        capture("phone-player-locked")
    }

    @Test
    fun brightness() {
        show(PhoneSamples.brightness)
        capture("phone-player-brightness")
    }

    @Test
    fun aDoubleTapJump() {
        show(PhoneSamples.jump)
        capture("phone-player-jump")
    }

    @Test
    fun statsForNerds() {
        show(PhoneSamples.stats)
        capture("phone-player-stats")
    }

    @Test
    fun statsForNerdsScrolledToTheNetwork() {
        show(PhoneSamples.stats)
        // The section after Network brought up from below: Network stands whole above it.
        compose.onNodeWithText("DISPLAY & DEVICE").performScrollTo()
        compose.waitForIdle()
        capture("phone-player-stats-network")
    }

    @Test
    fun subtitlesOverTheFilm() {
        show(PhoneSamples.playing.copy(controlsVisible = false), phoneLive(PlayerSamples.cue))
        capture("phone-player-subtitles")
    }

    @Test
    fun subtitlesKeepClearOfTheControls() {
        show(PhoneSamples.playing, phoneLive(PlayerSamples.cue))
        capture("phone-player-subtitles-controls")
    }

    @Test
    fun subtitlesInTheViewersOwnStyle() {
        val style =
            SubtitleStyle(
                size = SubtitleSize.Huge,
                color = SubtitleColor.Yellow,
                edge = SubtitleEdge.Box,
                boxDarkness = BoxDarkness.Dark,
                height = SubtitleHeight.Raised,
            )
        show(PhoneSamples.playing.copy(controlsVisible = false, subtitleStyle = style), phoneLive(PlayerSamples.cue))
        capture("phone-player-subtitles-styled")
    }

    @Test
    fun subtitlesWithAnOutlineAtTheirSmallest() {
        val style = SubtitleStyle(size = SubtitleSize.Small, edge = SubtitleEdge.Outline, height = SubtitleHeight.Low)
        show(PhoneSamples.playing.copy(controlsVisible = false, subtitleStyle = style), phoneLive(PlayerSamples.cue))
        capture("phone-player-subtitles-outline")
    }

    @Test
    fun styledSubtitlesKeepTheirOwnLookAndPlaceAndTakeOnlyTheSize() {
        val style = SubtitleStyle(size = SubtitleSize.Huge, color = SubtitleColor.Cyan, edge = SubtitleEdge.None)
        show(PhoneSamples.playing.copy(controlsVisible = false, subtitleStyle = style), phoneLive(*AssSamples.cues))
        capture("phone-player-subtitles-ass")
    }
}

/**
 * The player's sheet on the phone held upright (393 x 873 dp at 2.75x): full width, as the app's sheets are, where in
 * landscape it is centred over the film at most 600 dp wide.
 */
@Config(qualifiers = "w393dp-h873dp-port-440dpi")
class PlayerPhonePortraitScreenshotTest : ScreenshotTest() {
    @Before
    fun glassAndArt() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
    }

    @Test
    fun subtitlesAndAudioTakeTheWholeWidthUpright() {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                PlayerPhoneScreen(PhoneSamples.tracksPanel, phoneLive(), NoActions, SampleLevels)
            }
        }
        compose.waitForIdle()
        capture("phone-player-panel-portrait")
    }
}

/** The player on TV (960 x 540 dp). */
@OptIn(ExperimentalTestApi::class) // performKeyInput: the remote's Up
class PlayerTvScreenshotTest : TvScreenshotTest() {
    private fun show(state: PlayerUiState, live: PreviewLive = PreviewLive()) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, live, NoActions) } }
        compose.waitForIdle()
    }

    @Test
    fun aScopeFilmStoredAtSixteenByNineStaysAsItIsOnASixteenByNineScreen() {
        show(PlayerSamples.playing.copy(controlsVisible = false), PreviewLive(bars = ScopeInSixteenNine))
        capture("tv-player-fit-bars-kept")
    }

    @Test
    fun controlsShownWithPlayFocused() {
        show(PlayerSamples.playing)
        capture("tv-player-controls")
    }

    @Test
    fun subtitleOverTheVideoWithControlsHidden() {
        show(PlayerSamples.withSubtitles, PreviewLive(cues = listOf(PlayerSamples.cue)))
        capture("tv-player-subtitles")
    }

    @Test
    fun buffering() {
        show(PlayerSamples.buffering)
        capture("tv-player-buffering")
    }

    @Test
    fun theNoticeThatThePlayerSteppedDownToKeepPlaying() {
        show(PlayerSamples.steppedDown)
        capture("tv-player-stepped-down")
    }

    @Test
    fun theStepDownOfferedWithFocusOnItAfterUp() {
        show(PlayerSamples.stepDownOffer)
        compose.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
        compose.waitForIdle()
        capture("tv-player-step-down-offer")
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

    @Test
    fun statsOverlayScrolledToTheNetwork() {
        show(PlayerSamples.statsOverlay)
        compose.onNodeWithText("DISPLAY & DEVICE").performScrollTo()
        compose.waitForIdle()
        capture("tv-player-stats-network")
    }
}
