package codes.afk.velvet.feature.player

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.preview.CastSamples
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/** More's Cast on the phone, at the size the player's mock is drawn for, over a made-up film. */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerCastPhoneTest : ScreenshotTest() {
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
    fun moreHasTheCastsRow() {
        show(CastSamples.more)
        capture("phone-player-more-cast")
    }

    @Test
    fun withoutATokenMoreHasNoCast() {
        show(PhoneSamples.more)
        compose.onNodeWithTag("sheet:action:Cast").assertDoesNotExist()
    }

    @Test
    fun theCastIsAListToRead() {
        show(CastSamples.sheet)
        compose.onNodeWithTag("player:cast-1").assertIsDisplayed().assertHasNoClickAction()
        capture("phone-player-cast")
    }

    @Test
    @Config(qualifiers = "w873dp-h393dp-land-440dpi", fontScale = 2f)
    fun atLargeType() {
        show(CastSamples.sheet)
        capture("phone-player-cast-large-type")
    }

    @Test
    fun beingLookedUp() {
        show(CastSamples.looking)
        compose.onNodeWithTag("player:cast-looking").assertIsDisplayed()
    }

    @Test
    fun nobodyListed() {
        show(CastSamples.nobody)
        capture("phone-player-cast-nobody")
    }

    @Test
    fun noAnswer() {
        show(CastSamples.failed)
        capture("phone-player-cast-failed")
    }
}
