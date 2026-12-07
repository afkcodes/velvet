package codes.afk.velvet.feature.search

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.Edge
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.testing.tapAt
import codes.afk.velvet.core.testing.tapBeyond
import codes.afk.velvet.core.testing.tapJustInsideTheTarget
import codes.afk.velvet.feature.search.ui.phone.SearchPhoneScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Search's small controls answer a thumb in 48 dp each way, drawn where the mock has them: a tap 1 dp inside the edge
 * of the 48 dp square centred on a control, past what it draws, does what the control does and nothing else; and where
 * two controls' squares meet, the middle of the gap between what they draw is the line between them.
 */
class SearchTouchTargetsTest : PocoScreenshotTest() {
    private val actions = RecordingActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: SearchUiState) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone) {
                SearchPhoneScreen(state, actions)
            }
        }
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
    }

    private fun calls() = actions.calls.filter { !it.startsWith("query") }

    @Test
    fun thePlayPillDrawn42TallAnswersIn48() {
        show(SearchSamples.found)
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("search:play"), Edge.Top)
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("search:play"), Edge.Bottom)
        assertEquals(listOf("play:tt1", "play:tt1"), calls())
    }

    @Test
    fun theMyListCircleDrawn44AnswersIn48AndItsNeighbourKeepsItsOwnSide() {
        show(SearchSamples.found)
        // Hanji's circle is laid out in its 48 dp square: a tap 1 dp inside each edge of that square answers.
        val circle = compose.onNodeWithTag("search:my-list")
        assertEquals(48f, (circle.getBoundsInRoot().bottom - circle.getBoundsInRoot().top).value, 0.5f)
        for (edge in listOf(Edge.Top, Edge.Bottom, Edge.Left, Edge.Right)) compose.tapBeyond(circle, edge, (-1).dp)
        assertEquals(List(4) { "toggleTopList" }, calls())

        // The Play pill ends 10 dp before the circle: its own last dp is the pill's, and 2 dp past it is nobody's.
        val play = compose.onNodeWithTag("search:play").getBoundsInRoot()
        val middle = (play.top + play.bottom) / 2
        compose.tapAt(play.right - 1.dp, middle)
        compose.tapAt(play.right + 2.dp, middle)
        assertEquals(List(4) { "toggleTopList" } + "play:tt1", calls())
    }

    @Test
    fun aRecentSearchChipAnswersIn48AndTheChipUnderItSplitsTheGapWithIt() {
        val upper = "the long way round to the harbour lights"
        val lower = "slow current at the night desk, again"
        show(SearchUiState(recent = persistentListOf(upper, lower)))
        // A chip is drawn 32 tall and laid out in its 48 dp: a tap 1 dp inside the top of that answers.
        val first = compose.onNodeWithTag("search:recent:$upper")
        compose.tapBeyond(first, Edge.Top, (-1).dp)
        // The chip under it is drawn 16 dp below: their 48 dp meet, and the middle of the gap is the line.
        val a = first.getBoundsInRoot()
        val b = compose.onNodeWithTag("search:recent:$lower").getBoundsInRoot()
        assertEquals(0f, (b.top - a.bottom).value, 0.5f)
        val line = (a.bottom + b.top) / 2
        val x = (a.left + a.right) / 2
        compose.tapAt(x, line - 1.dp)
        compose.tapAt(x, line + 1.dp)
        assertEquals(listOf(upper, upper, lower).map { "recent:$it" }, calls())
    }

    @Test
    fun theClearLinkAnswersIn48AboveAndMeetsTheChipsUnderIt() {
        show(SearchSamples.recent)
        val link = compose.onNodeWithTag("search:clear-recent")
        compose.tapJustInsideTheTarget(link, Edge.Top)
        // The chips under it are laid out in their 48 dp: the link answers down to where a chip's square starts, and
        // the chip from there, so no tap between them is lost or goes to the wrong one.
        val a = link.getBoundsInRoot()
        val chip = compose.onNodeWithTag("search:recent:night desk").getBoundsInRoot()
        compose.tapAt((a.left + a.right) / 2, chip.top - 1.dp)
        compose.tapAt((chip.left + chip.right) / 2, chip.top + 1.dp)
        assertEquals(listOf("clearRecent", "clearRecent", "recent:night desk"), calls())
    }

    @Test
    fun theFieldsClearDrawn20AnswersAcrossTheField() {
        show(SearchSamples.found)
        // The clear is drawn small and answers over the field's whole 48 dp height: 1 dp inside its top and its foot.
        compose.onNodeWithTag("search:field").performTextInput("slow")
        compose.waitForIdle()
        val clear = compose.onNodeWithTag("search:clear")
        assertEquals(48f, (clear.getBoundsInRoot().bottom - clear.getBoundsInRoot().top).value, 0.5f)
        compose.tapBeyond(clear, Edge.Top, (-1).dp)
        compose.onNodeWithTag("search:field").performTextInput("slow")
        compose.waitForIdle()
        compose.tapBeyond(compose.onNodeWithTag("search:clear"), Edge.Bottom, (-1).dp)
        assertEquals(listOf("clear", "clear"), calls().filter { it == "clear" })
    }

    @Test
    fun theTryAgainLinkAnswersIn48() {
        show(SearchSamples.moviesMissed)
        compose.onNodeWithTag("search:list").performScrollToNode(hasTestTag("search:missed"))
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("search:retry"), Edge.Top)
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("search:retry"), Edge.Bottom)
        assertEquals(listOf("retryMissed", "retryMissed"), calls())
    }

    /**
     * The segments are drawn 46 dp tall and laid out 48, each spanning the whole 48: their bounds are the square, and 1
     * dp inside its top or its foot, outside the drawing, chooses.
     */
    @Test
    fun theFilterSegmentsAnswerIn48() {
        show(SearchSamples.foundWithSeries)
        val series = segment(SERIES).getBoundsInRoot()
        assertEquals(48f, (series.bottom - series.top).value, 0.1f)
        compose.tapAt((series.left + series.right) / 2, series.top + 1.dp)
        segment(SERIES).assertIsSelected()
        val movies = segment(MOVIES).getBoundsInRoot()
        compose.tapAt((movies.left + movies.right) / 2, movies.bottom - 1.dp)
        segment(MOVIES).assertIsSelected()
    }

    /** A segment of All, Movies and Series, by its place. */
    private fun segment(index: Int) =
        compose.onNode(hasTestTag("segment:$index") and hasAnyAncestor(hasTestTag("search:filter")))

    private companion object {
        const val SETTLED_MILLIS = 1_500L
        const val MOVIES = 1
        const val SERIES = 2
    }
}
