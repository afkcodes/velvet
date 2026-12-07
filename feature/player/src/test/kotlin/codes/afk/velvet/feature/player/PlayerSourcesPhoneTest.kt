package codes.afk.velvet.feature.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SourcesSamples
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The player's Sources on the phone, by touch: what opens them, and what their rows do. */
class PlayerSourcesPhoneTest : PhonePlayerTouchTest() {
    /** What the viewer did, but for the touches the list is told of. */
    private val done: List<String>
        get() = recorder.calls.filterNot { it == "sourcesTouched" }

    @Test
    fun theBarsButtonOpensThem() {
        show(PhoneSamples.playing)

        compose.onNodeWithTag("player:open-fit").assertDoesNotExist()
        tap("player:open-sources")

        assertEquals(listOf("open(Sources)"), recorder.calls)
    }

    @Test
    fun theOnePlayingIsTickedInItsCardAtTheTop() {
        show(SourcesSamples.phone)

        compose.onNodeWithTag("source:playing").assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("PLAYING NOW").assertIsDisplayed()
        compose.onNodeWithText("Who Is Alive? · 6 found").assertIsDisplayed()
    }

    @Test
    fun aRowIsChosenAndTheListHearsTheFingerFirst() {
        show(SourcesSamples.phone)

        tap("source:a/2")

        assertEquals("sourcesTouched", recorder.calls.first())
        assertEquals(listOf("source(a/2)"), done)
    }

    @Test
    fun theOnePlayingIsChosenAsAnyOther() {
        show(SourcesSamples.phone)

        tap("source:playing")

        assertEquals(listOf("source(playing)"), done)
    }

    @Test
    fun aClipSaysWhatItIsAndHowLongAndCanStillBeChosen() {
        show(SourcesSamples.phone)
        compose.onNodeWithTag("sources:list").performScrollToNode(hasTestTag("source:a/4"))

        compose.onNodeWithText("Not the real episode · 0:30 clip").assertIsDisplayed()
        tap("source:a/4")

        assertEquals(listOf("source(a/4)"), done)
    }

    @Test
    fun oneNotCachedSaysSoInTheTitlePagesWords() {
        show(SourcesSamples.phone)
        compose.onNodeWithTag("sources:list").performScrollToNode(hasTestTag("source:a/5"))

        compose
            .onNode(hasTestTag("source:a/5") and hasText("Downloads first") and hasText("TorBox"))
            .assertIsDisplayed()
    }

    @Test
    fun aResolutionIsChosen() {
        show(SourcesSamples.phone)

        tap("segment:2")

        assertEquals("sourceFilter(Only(resolution=FullHd))", done.single())
    }

    @Test
    fun whileTheAddOnsAreAskedThereIsASpinner() {
        show(SourcesSamples.phoneLooking)

        compose.onNodeWithTag("sources:searching").assertIsDisplayed()
        compose.onNodeWithText("Who Is Alive? · Looking for sources").assertIsDisplayed()
    }

    @Test
    fun whenNobodyHasItThatIsSaidAndTryAgainAsksAgain() {
        show(SourcesSamples.phoneNone)

        compose.onNodeWithText("No add-on has this yet ·").assertIsDisplayed()
        tap("btn:retry")

        assertEquals(listOf("sourcesAgain"), done)
    }

    @Test
    fun openedFromAboutTheyHaveTheWayBackToIt() {
        show(SourcesSamples.phoneFromAbout)

        tap("sheet:back")

        assertEquals(listOf("panelBack"), done)
    }

    @Test
    fun theFailureCardAndTheNoSoundNoticeStepAwayWhileThePanelIsUp() {
        show(SourcesSamples.phoneFailed)

        compose.onNodeWithTag("player:error").assertDoesNotExist()
        compose.onNodeWithTag("sources:list").assertIsDisplayed()
    }

    @Test
    fun aPictureFitIsChosenFromMoresRowWhichSaysTheOneSet() {
        show(PhoneSamples.more)

        compose.onNodeWithText("Picture").assertIsDisplayed()
        tap("sheet:action:Picture")

        assertEquals(listOf("open(Fit)"), recorder.calls)
    }

    @Test
    fun theListScrollsUnderAFingerWithoutChoosing() {
        show(SourcesSamples.phone)

        compose.onNodeWithTag("sources:list").performTouchInput {
            down(center)
            moveBy(Offset(0f, -200f))
            up()
        }
        compose.waitForIdle()

        assertTrue("sourcesTouched" in recorder.calls)
        assertEquals(emptyList<String>(), done)
    }
}
