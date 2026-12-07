package codes.afk.velvet.feature.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import codes.afk.velvet.feature.player.preview.PhoneSamples
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The player's menus on the phone, by touch: a panel at the right in landscape over the film, its choices, its rows
 * that open another panel in its place and the way back, and what puts it away (a choice, a tap on the film, Back).
 */
class PlayerPhoneMenusTest : PhonePlayerTouchTest() {
    @Test
    fun whileAMenuIsUpTheControlsAreAwayAndATapOnTheFilmBesideItClosesIt() {
        show(PhoneSamples.speed)

        compose.onNodeWithTag("sheet").assertIsDisplayed()
        compose.onNodeWithTag("player:controls").assertDoesNotExist()
        // Beside the panel, over the film: the dim takes the tap, not the film's own gestures under it.
        compose.onNodeWithTag("sheet:scrim").performTouchInput { click(Offset(width * .05f, height * .5f)) }
        compose.waitForIdle()

        assertEquals(listOf("closePanel"), recorder.calls)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
    }

    @Test
    fun inLandscapeTheMenuIsAPanelAtTheRightTheWindowsWholeHeightTheFilmBesideItWhereItWas() {
        show(PhoneSamples.speed)

        val screen = compose.onRoot().getBoundsInRoot()
        val panel = compose.onNodeWithTag("sheet").getBoundsInRoot()
        assertEquals(360f, (panel.right - panel.left).value, 0.5f)
        // Hanji's sheet floats 8 dp in from the window's end and foot (ADR 0020).
        assertEquals(screen.right.value - SHEET_INSET, panel.right.value, 0.5f)
        assertEquals(screen.bottom.value - SHEET_INSET, panel.bottom.value, 0.5f)
        // The film keeps the whole screen: the panel stands over it, nothing moves it aside.
        assertEquals(screen, compose.onNodeWithTag("screen:player").getBoundsInRoot())
    }

    @Test
    fun aSubtitleTrackIsChosenFromTheSheetWhichGoes() {
        show(PhoneSamples.tracksPanel)

        compose.onNodeWithTag("sheet:choice:English · SRT").assertIsSelected()
        tap("sheet:choice:Español · SRT")
        compose.waitForIdle()

        assertEquals(listOf("subtitle(2, 2)", "closePanel"), recorder.calls)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
    }

    @Test
    fun subtitlesAreTurnedOffFromTheSheet() {
        show(PhoneSamples.tracksPanel)

        tap("sheet:choice:Off")

        assertEquals(listOf("subtitle(null)", "closePanel"), recorder.calls)
    }

    @Test
    fun anAudioTrackIsChosenFromTheSheetOpenedAtTheAudio() {
        show(PhoneSamples.soundOn)

        // Opened from Audio: the audio's tracks are in view without a scroll.
        compose.onNodeWithTag("sheet:choice:English · Dolby Digital Plus 5.1 · Atmos").assertIsDisplayed()
        tap("sheet:choice:English · AAC 2.0")

        assertEquals(listOf("audio(1, 2)", "closePanel"), recorder.calls)
    }

    @Test
    fun theDelayRowsUnderTheTracksOpenTheDelaysInTheSheetsPlace() {
        show(PhoneSamples.tracksPanel)

        compose.onNodeWithTag("sheet:action:Subtitle delay").performScrollTo().performClick()
        compose.onNodeWithTag("sheet:action:Audio delay").performScrollTo().performClick()

        assertEquals(listOf("open(SubtitleDelay)", "open(AudioDelay)"), recorder.calls)
    }

    @Test
    fun anEpisodeOrASeasonIsChosenFromItsSheet() {
        show(PhoneSamples.episodesPanel)

        tap("player:episode-tt11280740:2:4")
        // Season 1, the first of the two: segments are tagged by their place.
        tap("segment:0")

        assertEquals(listOf("playEpisode(tt11280740:2:4)", "season(1)"), recorder.calls)
    }

    @Test
    fun aSpeedIsChosenAndTheSheetGoes() {
        show(PhoneSamples.speed)

        compose.onNodeWithTag("sheet:choice:1.25×").assertIsSelected()
        tap("sheet:choice:1.5×")
        compose.waitForIdle()

        assertEquals(listOf("speed(1.5)", "closePanel"), recorder.calls)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
    }

    @Test
    fun aPictureFitIsChosenAndTheSheetGoes() {
        show(PhoneSamples.fit)

        compose.onNodeWithTag("sheet:choice:Fit").assertIsSelected()
        tap("sheet:choice:Fill")

        assertEquals(listOf("fit(Fill)", "closePanel"), recorder.calls)
    }

    @Test
    fun aSleepTimeIsChosenAndTheSheetGoes() {
        show(PhoneSamples.sleep)

        tap("sheet:choice:30 min")

        assertEquals(listOf("sleep(Minutes30)", "closePanel"), recorder.calls)
    }

    @Test
    fun moreOpensWhatItListsAndStaysUpForTheSheetThatTakesItsPlace() {
        show(PhoneSamples.more)

        tap("sheet:action:Sleep timer")
        tap("sheet:action:Audio delay")
        tap("sheet:action:Subtitle delay")
        tap("sheet:action:Stats for nerds")
        tap("sheet:action:About this release")

        assertEquals(
            listOf("open(Sleep)", "open(AudioDelay)", "open(SubtitleDelay)", "stats", "toggleControls", "open(About)"),
            recorder.calls,
        )
        compose.onNodeWithText("+120 ms").assertIsDisplayed()
    }

    @Test
    fun aDelayMovesTenMillisecondsATapAndAHundredALongPress() {
        show(PhoneSamples.audioDelay)

        tap("player:delay-Later")
        compose.onNodeWithTag("player:delay-Earlier").performTouchInput { longClick() }

        assertEquals(listOf("audioDelay(1)", "audioDelay(-10)"), recorder.calls)
    }

    @Test
    fun aboutThisReleaseNamesItAndOffersAnother() {
        show(PhoneSamples.about)

        compose.onNodeWithText("Severance.S02E03.2160p.ATVP.WEB-DL.DV.HDR.DDP5.1.Atmos.H.265").assertExists()
        compose.onNodeWithText("AIOStreams").assertExists()
        tap("sheet:action:Choose another release")

        assertEquals(listOf("open(Sources)"), recorder.calls)
    }

    @Test
    fun backPutsAMenuOpenedByItselfAwayFirst() {
        show(PhoneSamples.speed)

        back()

        assertEquals(listOf("closePanel"), recorder.calls)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
    }

    @Test
    fun aMenuOpenedFromAnotherHasTheWayBackToItOnItsArrowAndOnBack() {
        show(PhoneSamples.sleep)

        compose.onNodeWithTag("sheet:back").assertIsDisplayed()
        tap("sheet:back")
        back()

        assertEquals(listOf("panelBack", "panelBack"), recorder.calls)
        compose.onNodeWithTag("sheet").assertIsDisplayed()
    }

    @Test
    fun aMenuOpenedByItselfHasNoWayBack() {
        show(PhoneSamples.speed)

        compose.onNodeWithTag("sheet:back").assertDoesNotExist()
    }

    private companion object {
        /** How far Hanji's sheet floats in from the window's edges. */
        const val SHEET_INSET = 8f
    }
}
