package codes.afk.velvet.feature.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.detail.preview.DetailSamples
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The line under Resume on the phone, on the POCO (393 dp) and wider phones such as the Motorola, at the viewer's usual
 * size and at 130 % and 200 %: Start over does what the menu's does; what is left and Start over are never cut short;
 * Start over ends the line when both fit on it and takes its own line under the words when not; its 48 dp target takes
 * nothing of Play's or Play picks'.
 */
@Config(qualifiers = "w393dp-h873dp-440dpi")
class DetailPhoneResumeLineTest : ScreenshotTest() {
    private val actions = RecordingDetailActions()
    private var state by mutableStateOf<DetailUiState>(DetailSamples.movieResuming)

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(page: DetailUiState) {
        state = page
        compose.setContent { DetailPhoneHost(state, actions) }
        // Play at the top, so the line and Play picks are in the window at any size.
        compose.onNodeWithTag("detail:list").performScrollToKey("actions")
        compose.waitForIdle()
    }

    private fun showNext(page: DetailUiState) {
        compose.runOnIdle { state = page }
        compose.waitForIdle()
    }

    @Test
    fun startOverUnderResumeDoesWhatTheMenusStartOverDoes() {
        show(DetailSamples.movieResuming)
        compose.onNodeWithTag("btn:start-over").assertTextEquals("Start over").performClick()
        val underResume = actions.calls.toList()
        actions.calls.clear()

        compose.onNodeWithTag("btn:more").performClick()
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
        compose.onNodeWithTag("sheet:action:Start over").performClick()
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()

        assertEquals(listOf("action ${TitleAction.StartOver("tt9000")}"), underResume)
        assertEquals("the menu's Start over asks for the same", underResume, actions.calls)
    }

    @Test
    fun withoutStartOverInTheMenuTheLineOnlySaysWhatIsLeft() {
        show(DetailSamples.movieResuming.copy(menu = persistentListOf()))
        compose.onNodeWithText("1 h 12 min left").assertIsDisplayed()
        compose.onNodeWithTag("btn:start-over").assertDoesNotExist()
    }

    @Test
    fun aFilmsLineEndsWithStartOver() {
        show(DetailSamples.movieResuming)
        assertEquals(Placement.After, laidOutWhole(FILM_LEFT))
    }

    @Test
    fun anEpisodesLineEndsWithStartOverWhenBothFit() {
        show(DetailSamples.series)
        assertEquals(Placement.After, laidOutWhole(EPISODE_LEFT))
    }

    @Test
    fun aLineTooLongForBothPutsStartOverUnderIt() {
        val series = DetailSamples.series
        show(series.copy(play = series.play?.copy(line = LONG_EPISODE_LEFT)))
        assertEquals(Placement.Under, laidOutWhole(LONG_EPISODE_LEFT))
    }

    @Test
    @Config(fontScale = 1.3f)
    fun at130PercentNothingIsCutShort() {
        show(DetailSamples.movieResuming)
        laidOutWhole(FILM_LEFT)
        showNext(DetailSamples.series)
        laidOutWhole(EPISODE_LEFT)
    }

    @Test
    @Config(fontScale = 2f)
    fun at200PercentOnThePocoStartOverTakesItsOwnLineAndNothingIsCutShort() {
        show(DetailSamples.movieResuming)
        assertEquals(Placement.Under, laidOutWhole(FILM_LEFT))
        showNext(DetailSamples.series)
        assertEquals(Placement.Under, laidOutWhole(EPISODE_LEFT))
    }

    /** The Motorola's 1264 px at 3x. */
    @Test
    @Config(qualifiers = "w421dp-h926dp-480dpi", fontScale = 2f)
    fun at200PercentOnTheMotoNothingIsCutShort() {
        show(DetailSamples.movieResuming)
        laidOutWhole(FILM_LEFT)
        showNext(DetailSamples.series)
        laidOutWhole(EPISODE_LEFT)
    }

    /** The same 1264 px at 2.75x. */
    @Test
    @Config(qualifiers = "w460dp-h1011dp-440dpi", fontScale = 2f)
    fun at200PercentOnAWiderPhoneNothingIsCutShort() {
        show(DetailSamples.movieResuming)
        laidOutWhole(FILM_LEFT)
        showNext(DetailSamples.series)
        laidOutWhole(EPISODE_LEFT)
    }

    private enum class Placement {
        After,
        Under,
    }

    /**
     * Checks the line that says [left]: neither its words nor Start over is ellipsized or overflows; Start over is
     * after the words on their line or under them, inside the page's sides; its target is at least 48 dp each way and
     * between Play and Play picks. Says where Start over went.
     */
    private fun laidOutWhole(left: String): Placement {
        val words = hasText(left)
        val start = hasTestTag("btn:start-over")
        assertWhole(words)
        assertWhole(start)
        val wordsAt = bounds(words)
        val startAt = bounds(start)
        val page = compose.onNodeWithTag("detail:list").getBoundsInRoot()
        val play = compose.onNodeWithTag("btn:play").getBoundsInRoot()
        val picks = compose.onNodeWithTag("btn:sources").getBoundsInRoot()

        assertTrue("a 48 dp target: $startAt", startAt.height >= TARGET && startAt.width >= TARGET)
        assertTrue("under Play's foot: $startAt, $play", startAt.top >= play.bottom)
        assertTrue("over Play picks: $startAt, $picks", startAt.bottom <= picks.top)
        assertTrue("inside the page's side: $startAt", startAt.right <= page.right - SIDE)
        val middle = (startAt.top + startAt.bottom) / 2
        return if (startAt.left >= wordsAt.right) {
            assertEquals("on the words' line", (wordsAt.top + wordsAt.bottom).value / 2, middle.value, LINE_SLACK)
            Placement.After
        } else {
            assertTrue("under the words: $startAt, $wordsAt", middle >= wordsAt.bottom)
            assertEquals("at their start", wordsAt.left.value, startAt.left.value, EDGE_SLACK)
            Placement.Under
        }
    }

    private fun bounds(matcher: SemanticsMatcher): DpRect =
        compose.onNode(matcher, useUnmergedTree = true).getBoundsInRoot()

    /**
     * Every word of [matcher]'s text is laid out and in its bounds: no line ellipsized, the last ending with the text,
     * no line wider than the text's layout and none past its foot. (A plain text's result is made at its constraints'
     * width, so its `didOverflowWidth` is no measure of it.)
     */
    private fun assertWhole(matcher: SemanticsMatcher) {
        val node = compose.onNode(matcher, useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val text = layout.layoutInput.text
        val lines = layout.lineCount
        repeat(lines) { line ->
            assertFalse("\"$text\" is ellipsized on line $line", layout.isLineEllipsized(line))
            assertTrue("\"$text\" is cut on line $line", layout.getLineRight(line) <= layout.size.width + 1f)
        }
        assertEquals("all of \"$text\" is laid out", text.length, layout.getLineEnd(lines - 1))
        assertFalse("\"$text\" runs past its foot", layout.didOverflowHeight)
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
        const val FILM_LEFT = "1 h 12 min left"
        const val EPISODE_LEFT = "Who Is Calling? · 31 min left"
        const val LONG_EPISODE_LEFT = "The Story Filed Before It Happened · 31 min left"
        /** 48 dp, less what turning whole pixels back into dp leaves over. */
        val TARGET = 47.99.dp
        val SIDE = 20.dp

        /** The words and Start over share a baseline, not a middle: their types differ by 1 sp. */
        const val LINE_SLACK = 3f
        const val EDGE_SLACK = 0.5f
    }
}
