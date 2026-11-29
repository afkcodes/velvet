package codes.afk.velvet.feature.player

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Night mode and dialogue boost on the phone, under the audio tracks of the Subtitles & Audio sheet, at the POCO's size
 * in landscape: off, on, and quiet with the reason when the sound goes to a receiver as it is.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerSoundPhoneTest : ScreenshotTest() {
    private val recorder = RecordingActions()

    @Before
    fun glassAndArt() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
    }

    private fun show(state: PlayerUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, phoneLive(), recorder.actions, SampleLevels) }
        }
        compose.waitForIdle()
    }

    // A row takes its switch's state, as the row is what is pressed.
    private fun switchOf(tag: String) = compose.onNodeWithTag(tag)

    private fun scrollTo(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo()
        compose.waitForIdle()
    }

    @Test
    fun theSwitchesStandUnderTheAudioTracksBothOff() {
        show(PhoneSamples.tracksPanel)
        scrollTo("player:dialogue-boost")

        switchOf("player:night-mode").assertIsOff()
        switchOf("player:dialogue-boost").assertIsOff()
        compose.onNodeWithTag("player:sound-passed-through").assertDoesNotExist()
        capture("phone-player-sound-off")
    }

    @Test
    fun bothOn() {
        show(PhoneSamples.soundOn)
        scrollTo("player:dialogue-boost")

        switchOf("player:night-mode").assertIsOn()
        switchOf("player:dialogue-boost").assertIsOn()
        capture("phone-player-sound-on")
    }

    @Test
    fun aTapOnARowTurnsItsSwitch() {
        show(PhoneSamples.soundOn)
        scrollTo("player:dialogue-boost")

        compose.onNodeWithTag("player:night-mode").performClick()
        compose.onNodeWithTag("player:dialogue-boost").performClick()

        assertEquals(listOf("nightMode(false)", "dialogueBoost(false)"), recorder.calls)
    }

    @Test
    fun theProfileBuildsListeningTestIsAThirdSwitchThatATapTurns() {
        show(PhoneSamples.soundListeningTest)
        scrollTo("player:listening-test")

        switchOf("player:listening-test").assertIsOn()
        capture("phone-player-sound-listening-test")
        compose.onNodeWithTag("player:listening-test").performClick()
        assertEquals(listOf("handToSystem(false)"), recorder.calls)
    }

    @Test
    fun withTheSoundPassedThroughNeitherActsAndOneLineSaysWhy() {
        show(PhoneSamples.soundPassedThrough)
        scrollTo("player:sound-passed-through")

        compose.onNodeWithTag("player:sound-passed-through").assertIsDisplayed()
        compose.onNodeWithTag("player:night-mode").assertIsNotEnabled()
        compose.onNodeWithTag("player:night-mode").performClick()
        assertTrue(recorder.calls.none { it.startsWith("nightMode") })
        capture("phone-player-sound-passed-through")
    }
}
