package codes.afk.velvet.feature.player

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PlaceholderSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/** The note that a source was a placeholder, and the card when every source tried was, on the phone on its side. */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerPhonePlaceholderScreenshotTest : PhonePlaceholderScreenshots() {
    @Test
    fun theNoteThatTheNextSourcePlays() {
        show(PlaceholderSamples.phoneNote)
        capture("phone-player-placeholder-note")
    }

    @Test
    fun everySourceTriedWasAPlaceholder() {
        show(PlaceholderSamples.phoneNoneLeft)
        capture("phone-player-only-placeholders")
    }
}

/** The longest words of the note, on the phone held upright: they must fit its width. */
@Config(qualifiers = "w393dp-h873dp-port-440dpi")
class PlayerPhonePlaceholderPortraitScreenshotTest : PhonePlaceholderScreenshots() {
    @Test
    fun theNoteThatTheNextSourcePlaysOfAnEpisode() {
        show(PlaceholderSamples.phoneEpisodeNote)
        capture("phone-player-placeholder-note-portrait")
    }
}

abstract class PhonePlaceholderScreenshots : ScreenshotTest() {
    @Before
    fun glassAndArt() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
    }

    internal fun show(state: PlayerUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, phoneLive(), NoActions, SampleLevels) }
        }
        compose.waitForIdle()
    }
}

/** The same on TV: the note stands where the step down's does and takes no focus; the card's button does. */
class PlayerTvPlaceholderScreenshotTest : TvScreenshotTest() {
    private fun show(state: PlayerUiState) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, PreviewLive(), NoActions) } }
        compose.waitForIdle()
    }

    @Test
    fun theNoteThatTheNextSourcePlays() {
        show(PlaceholderSamples.tvNote)
        capture("tv-player-placeholder-note")
    }

    @Test
    fun everySourceTriedWasAPlaceholderWithChooseAnotherFocused() {
        show(PlaceholderSamples.tvNoneLeft)
        compose.onNodeWithTag("player:another").assertIsFocused()
        capture("tv-player-only-placeholders")
    }
}
