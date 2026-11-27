package codes.afk.velvet.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.CHAPTERS_SHEET
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The chapters on the phone, at the POCO's size in landscape under the app's one sheet, as the player stands in the
 * app: the cuts in the seek bar, the name under a finger that scrubs, More's row and the list on the sheet.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerChaptersPhoneTest : ScreenshotTest() {
    private val recorder = RecordingActions()
    private lateinit var sheet: SheetState
    private var state by mutableStateOf(PhoneSamples.withChapters)

    @Before
    fun glassAndArt() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
    }

    private fun show(shown: PlayerUiState) {
        state = shown
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                sheet = rememberSheetState()
                val pages = rememberBackdrop()
                CompositionLocalProvider(LocalSheet provides sheet) {
                    Box(Modifier.fillMaxSize()) {
                        PlayerPhoneScreen(
                            state,
                            phoneLive(),
                            recorder.actions,
                            SampleLevels,
                            Modifier.backdropSource(pages),
                        )
                        SheetHost(sheet, pages)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    /** More's row raises the list, and the popover goes, as the screen's state says once More is closed. */
    private fun openTheList() {
        show(PhoneSamples.moreWithChapters)
        compose.onNodeWithTag("player:more-chapters").performClick()
        state = PhoneSamples.withChapters
        compose.waitForIdle()
    }

    @Test
    fun theSeekBarIsCutWhereEachChapterStarts() {
        show(PhoneSamples.withChapters)
        capture("phone-player-chapters-seek-bar")
    }

    @Test
    fun moreOffersTheChaptersWithWhereThePlayheadIsAmongThem() {
        show(PhoneSamples.moreWithChapters)

        compose.onNodeWithTag("player:more-chapters").assertExists()
        capture("phone-player-chapters-more")
    }

    @Test
    fun withSixRowsMoreReachesWhereTheEndCirclesStandSoTheyStepAsideAndComeBackToWorkWhenItCloses() {
        show(PhoneSamples.withChapters)
        val lock = compose.onNodeWithTag("player:lock").getBoundsInRoot()

        state = PhoneSamples.moreWithChapters
        compose.waitForIdle()

        // More with the chapters and About rises past the circles' foot: they are gone while it is open.
        assertTrue(compose.onNodeWithTag("player:popover").getBoundsInRoot().top < lock.bottom)
        compose.onNodeWithTag("player:pip").assertDoesNotExist()
        compose.onNodeWithTag("player:lock").assertDoesNotExist()

        state = PhoneSamples.withChapters
        compose.waitForIdle()
        compose.onNodeWithTag("player:pip").performClick()
        compose.onNodeWithTag("player:lock").performClick()

        assertEquals(listOf("enterPictureInPicture", "lock"), recorder.calls)
    }

    @Test
    fun moreHasNoChaptersRowForAFileWithout() {
        show(PhoneSamples.more)

        compose.onNodeWithTag("player:more-chapters").assertDoesNotExist()
    }

    @Test
    fun theListRisesOnTheSheetWithTheCurrentChapterTickedAndAnUnnamedOneNamedByItsPlace() {
        openTheList()

        assertTrue(sheet.isShowing(CHAPTERS_SHEET))
        assertEquals("closePanel", recorder.calls.last())
        compose.onNodeWithTag("sheet:choice:The Break Room").assertIsSelected()
        compose.onNodeWithTag("sheet:choice:Opening Titles").assertIsNotSelected()
        compose.onNodeWithTag("sheet:choice:Chapter 3").assertExists()
        capture("phone-player-chapters")
    }

    @Test
    fun tappingAChapterPlaysFromItsStartAndTheSheetGoes() {
        openTheList()

        compose.onNodeWithTag("sheet:choice:Woe's Hollow").performClick()
        compose.waitForIdle()

        assertEquals("chapter(4)", recorder.calls.last())
        assertFalse(sheet.isOpen)
    }

    @Test
    fun aFingerOnTheBarSaysWhichChapterItWouldLandIn() {
        show(PhoneSamples.withChapters)

        // 49:16 long: a third of the way is 16:25, in the third chapter (unnamed); 36 % is 17:44, "The Break Room".
        compose.onNodeWithTag("player:scrub").performTouchInput {
            down(Offset(width * .1f, height / 2f))
            moveTo(Offset(width * .36f, height / 2f))
        }
        compose.waitForIdle()

        compose.onNodeWithTag("player:elapsed").assertTextEquals("17:44 · The Break Room")
    }
}
