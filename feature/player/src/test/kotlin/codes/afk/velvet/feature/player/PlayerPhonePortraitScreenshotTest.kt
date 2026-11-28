package codes.afk.velvet.feature.player

import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The player's menus on the phone held upright (393 x 873 dp at 2.75x): the sheet from the foot, full width, as the
 * app's sheets are, where in landscape they are a panel at the right.
 */
@Config(qualifiers = "w393dp-h873dp-port-440dpi")
class PlayerPhonePortraitScreenshotTest : ScreenshotTest() {
    @Before
    fun glassAndArt() {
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
    fun subtitlesAndAudioTakeTheWholeWidthUpright() {
        show(PhoneSamples.tracksPanel)
        capture("phone-player-panel-portrait")
    }

    @Test
    fun moreTakesTheWholeWidthUpright() {
        show(PhoneSamples.more)
        capture("phone-player-more-portrait")
    }
}
