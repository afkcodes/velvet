package codes.afk.velvet.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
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
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The chapters on the phone, at the POCO's size in landscape under the app's one sheet, as the player stands in the
 * app: the cuts in the seek bar, the name under a finger that scrubs, More's row and the list on the player's own
 * sheet, fogged over the film (never on the app's sheet, whose glass cannot see the film).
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

    private fun panel() = compose.onNodeWithTag("sheet").getBoundsInRoot()

    /** More's row opens the chapters' panel, whose sheet takes More's place once the screen's state says so. */
    private fun openTheList() {
        show(PhoneSamples.moreWithChapters)
        compose.onNodeWithTag("sheet:action:Chapters").performClick()
        assertEquals("open(Chapters)", recorder.calls.last())
        state = PhoneSamples.chaptersSheet
        compose.waitForIdle()
        // The sheet takes no touch for a moment after what it shows changes, so a second tap that comes too soon
        // chooses nothing: a finger waits that long.
        compose.mainClock.advanceTimeBy(SETTLE_MS)
    }

    @Test
    fun theSeekBarIsCutWhereEachChapterStarts() {
        show(PhoneSamples.withChapters)
        capture("phone-player-chapters-seek-bar")
    }

    @Test
    fun moreOffersTheChaptersWithWhereThePlayheadIsAmongThem() {
        show(PhoneSamples.moreWithChapters)

        compose.onNodeWithTag("sheet:action:Chapters").assertIsDisplayed()
        compose.onNodeWithText("4 of 6").assertIsDisplayed()
        capture("phone-player-chapters-more")
    }

    @Test
    fun withSixRowsMoreScrollsUnderItsNameWhileTheControlsAreAwayAndTheyWorkOnceItGoes() {
        show(PhoneSamples.withChapters)

        state = PhoneSamples.moreWithChapters
        compose.waitForIdle()

        compose.onNodeWithTag("player:lock").assertDoesNotExist()
        val name = compose.onNodeWithText("More").getBoundsInRoot()
        compose.onNodeWithTag("sheet:action:About this release").performScrollTo().assertIsDisplayed()
        // The name stays where it stood: only the rows under it move.
        assertEquals(name, compose.onNodeWithText("More").getBoundsInRoot())
        val last = compose.onNodeWithTag("sheet:action:About this release").getBoundsInRoot()
        assertTrue("${last.top} under ${name.bottom}", last.top > name.bottom)

        state = PhoneSamples.withChapters
        compose.waitForIdle()
        compose.onNodeWithTag("sheet").assertDoesNotExist()
        compose.onNodeWithTag("player:pip").performClick()
        compose.onNodeWithTag("player:lock").performClick()

        assertEquals(listOf("enterPictureInPicture", "lock"), recorder.calls)
    }

    @Test
    fun moreHasNoChaptersRowForAFileWithout() {
        show(PhoneSamples.more)

        compose.onNodeWithTag("sheet:action:Sleep timer").assertIsDisplayed()
        compose.onNodeWithTag("sheet:action:Chapters").assertDoesNotExist()
    }

    @Test
    fun theListTakesMoresPlaceOnThePlayersSheetWithTheCurrentChapterTickedAndAnUnnamedOneNamedByItsPlace() {
        openTheList()

        assertFalse("the app's sheet stays down", sheet.isOpen)
        compose.onNodeWithTag("sheet:choice:The Break Room").assertIsSelected()
        compose.onNodeWithTag("sheet:choice:Opening Titles").assertIsNotSelected()
        compose.onNodeWithTag("sheet:choice:Chapter 3").assertExists()
        compose.onNodeWithText("17:04").assertExists()
        capture("phone-player-chapters")
    }

    @Test
    fun moreGivesWayToTheChaptersInPlaceAndNeverGoesAwayBetween() {
        show(PhoneSamples.moreWithChapters)
        val rest = panel()

        compose.mainClock.autoAdvance = false
        state = PhoneSamples.chaptersSheet
        // Frame by frame through the change: the panel keeps its place, never put away and brought back.
        repeat(FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            assertEquals(rest.left.value, panel().left.value, 1f)
            assertEquals(rest.top.value, panel().top.value, 1f)
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        compose.onNodeWithTag("sheet:choice:The Break Room").assertIsSelected()
        assertEquals(listOf<String>(), recorder.calls)
    }

    @Test
    fun tappingAChapterPlaysFromItsStartAndLowersTheSheet() {
        openTheList()

        compose.onNodeWithTag("sheet:choice:Woe's Hollow").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(listOf("open(Chapters)", "chapter(4)", "closePanel"), recorder.calls)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
    }

    @Test
    fun manyChaptersScrollUnderTheirNameAndTheLastComesToRestClearOfTheFoot() {
        show(PhoneSamples.withChapters)

        state = PhoneSamples.manyChapters
        compose.waitForIdle()

        // Scrolled to their end, the last stands its foot's 10 dp over the window's foot, not cut by it.
        val screen = compose.onAllNodes(isRoot()).onFirst().getBoundsInRoot()
        compose.onNodeWithTag("sheet").performTouchInput { repeat(3) { swipeUp() } }
        compose.waitForIdle()
        val last = compose.onNodeWithTag("sheet:choice:End Credits").getBoundsInRoot()
        assertEquals(screen.bottom.value - FOOT_DP, last.bottom.value, 1f)
    }

    @Test
    fun manyChaptersOpenWithTheOnePlayingInView() {
        show(PhoneSamples.withChapters)

        state = PhoneSamples.manyChapters
        compose.waitForIdle()

        // It opens with the chapter playing (the eighth of fourteen) in view, the first a scroll away.
        compose.onNodeWithTag("sheet:choice:The Break Room").assertIsDisplayed().assertIsSelected()
        compose.onNodeWithTag("sheet:choice:Previously on Severance").assertIsNotDisplayed()
        compose.onNodeWithTag("sheet:choice:End Credits").performScrollTo().performClick()

        assertEquals("chapter(13)", recorder.calls.first())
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

        // What the finger would land on, drawn over the bar (the screenshot) and said by the bar.
        compose
            .onNodeWithTag("player:scrub")
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "17:44 of 49:16 · The Break Room")
            )
        capture("phone-player-chapters-scrub")
    }

    private companion object {
        /** Half a second of frames: longer than the sheet's change of height and its settling. */
        const val FRAMES = 30

        /** Longer than the sheet's wait before it takes touches again. */
        const val SETTLE_MS = 400L

        /** The room under a sheet's last row, with no bar at the window's foot (`sheetFoot`). */
        const val FOOT_DP = 10f
    }
}
