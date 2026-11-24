package codes.afk.velvet.feature.search

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.bakeRoomGrain
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.Edge
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.testing.tapAt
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
        bakeRoomGrain(ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density)
    }

    private fun show(state: SearchUiState) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone) {
                val pages = rememberBackdrop()
                Box(Modifier.fillMaxSize()) { SearchPhoneScreen(state, actions, Modifier.backdropSource(pages)) }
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
    fun theMyListCircleDrawn42AnswersIn48AndItsNeighbourKeepsItsOwnSide() {
        show(SearchSamples.found)
        val circle = compose.onNodeWithTag("search:my-list")
        for (edge in listOf(Edge.Top, Edge.Bottom, Edge.Left, Edge.Right)) compose.tapJustInsideTheTarget(circle, edge)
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
        val first = compose.onNodeWithTag("search:recent:$upper")
        compose.tapJustInsideTheTarget(first, Edge.Top)
        // The chip under it is 8 dp below: its 6 dp and this one's 6 dp meet, and the middle of the gap is the line.
        val a = first.getBoundsInRoot()
        val b = compose.onNodeWithTag("search:recent:$lower").getBoundsInRoot()
        assertEquals(8f, (b.top - a.bottom).value, 0.5f)
        val line = (a.bottom + b.top) / 2
        val x = (a.left + a.right) / 2
        compose.tapAt(x, line - 1.dp)
        compose.tapAt(x, line + 1.dp)
        assertEquals(listOf(upper, upper, lower).map { "recent:$it" }, calls())
    }

    @Test
    fun theClearLinkAnswersIn48AboveAndSplitsTheGapWithTheChipsUnderIt() {
        show(SearchSamples.recent)
        val link = compose.onNodeWithTag("search:clear-recent")
        compose.tapJustInsideTheTarget(link, Edge.Top)
        val a = link.getBoundsInRoot()
        val chip = compose.onNodeWithTag("search:recent:night desk").getBoundsInRoot()
        val line = (a.bottom + chip.top) / 2
        val x = (a.left + a.right) / 2
        compose.tapAt(x, line - 1.dp)
        compose.tapAt(x, line + 1.dp)
        assertEquals(listOf("clearRecent", "clearRecent", "recent:night desk"), calls())
    }

    @Test
    fun theFieldsClearCircleDrawn36AnswersIn48() {
        show(SearchSamples.found)
        compose.onNodeWithTag("search:field").performTextInput("slow")
        compose.waitForIdle()
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("search:clear"), Edge.Top)
        compose.onNodeWithTag("search:field").performTextInput("slow")
        compose.waitForIdle()
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("search:clear"), Edge.Bottom)
        assertEquals(listOf("clear", "clear"), calls().filter { it == "clear" })
    }

    @Test
    fun theTryAgainLinkAnswersIn48() {
        show(SearchSamples.moviesMissed)
        compose.onNodeWithTag("search:missed").performScrollTo()
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("search:retry"), Edge.Top)
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("search:retry"), Edge.Bottom)
        assertEquals(listOf("retryMissed", "retryMissed"), calls())
    }

    @Test
    fun theFilterSegmentsAnswerIn48() {
        show(SearchSamples.foundWithSeries)
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("segment:Series"), Edge.Top)
        compose.onNodeWithTag("segment:Series").assertIsSelected()
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("segment:Movies"), Edge.Bottom)
        compose.onNodeWithTag("segment:Movies").assertIsSelected()
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
    }
}
