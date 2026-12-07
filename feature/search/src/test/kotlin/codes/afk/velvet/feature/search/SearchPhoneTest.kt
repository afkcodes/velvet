package codes.afk.velvet.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.PhoneTabBar
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.search.ui.phone.SearchPhoneScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Every state of Search on the phone at the size its mocks are drawn for (the POCO: 393 x 873 dp, its insets, live
 * glass), under the app's tab bar; and touch.
 */
class SearchPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(
        state: SearchUiState,
        name: String? = null,
        paper: Paper = Paper.Ink,
        accent: Accent = Accent.Scarlet,
    ) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone, paper, accent) {
                val pages = rememberBackdrop()
                Box(Modifier.fillMaxSize()) {
                    SearchPhoneScreen(state, actions, Modifier.backdropSource(pages))
                    PhoneTabBar(PhoneTabs, TopDestination.Search, {}, pages, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        // Pictures and the results arrive over a moment.
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
        if (name != null) captureWindow(name)
    }

    @Test fun recentSearches() = show(SearchSamples.recent, "phone-search-recent")

    @Test @Config(fontScale = 1.3f) fun recentAtFont130() = show(SearchSamples.recent, "phone-search-recent-font-130")

    @Test @Config(fontScale = 2f) fun recentAtFont200() = show(SearchSamples.recent, "phone-search-recent-font-200")

    @Test
    @Config(fontScale = 2f)
    fun foundAtFont200() = show(SearchSamples.foundWithSeries, "phone-search-found-font-200")

    @Test
    @Config(fontScale = 1.3f)
    fun foundAtFont130() = show(SearchSamples.foundWithSeries, "phone-search-found-font-130")

    @Test fun browseWithNothingRecent() = show(SearchSamples.browseOnly, "phone-search-browse")

    @Test
    fun browseScrolled() {
        show(SearchSamples.recent)
        compose.onNodeWithTag("search:list").performScrollToNode(hasTestTag("search:browse:Mystery"))
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
        captureWindow("phone-search-browse-scrolled")
    }

    @Test
    fun `a genre's tile opens its catalog on that genre`() {
        show(SearchSamples.recent)

        compose.onNodeWithTag("search:list").performScrollToNode(hasTestTag("search:browse:Sci-Fi"))
        compose.onNodeWithTag("search:browse:Sci-Fi").performClick()

        assertEquals(listOf("browse:top:Sci-Fi"), actions.calls.filter { it.startsWith("browse") })
    }

    @Test fun nothingTypedAndNothingRecent() = show(SearchSamples.hint, "phone-search-hint")

    @Test fun searching() = show(SearchSamples.searching, "phone-search-searching")

    @Test fun found() = show(SearchSamples.found, "phone-search-found")

    @Test fun foundMoviesAndSeries() = show(SearchSamples.foundWithSeries, "phone-search-found-series")

    @Test fun foundAndInMyList() = show(SearchSamples.foundOnList, "phone-search-found-on-list")

    @Test fun someAddOnsStillWorking() = show(SearchSamples.partial, "phone-search-partial")

    @Test fun nothingFound() = show(SearchSamples.empty, "phone-search-empty")

    @Test fun aCatalogDidNotAnswer() = show(SearchSamples.moviesMissed, "phone-search-missed")

    @Test
    fun `a missed catalog is named under the results and Try again asks it again`() {
        show(SearchSamples.moviesMissed)

        compose.onNodeWithTag("search:list").performScrollToNode(hasTestTag("search:missed"))
        compose.onNodeWithTag("search:missed").assertIsDisplayed()
        compose.onNode(hasText("Movies from Cinemeta didn’t answer ·")).assertExists()
        compose.onNodeWithTag("search:retry").performClick()

        assertEquals(listOf("retryMissed"), actions.calls.filter { it.startsWith("retry") })
    }

    @Test
    fun `while it asks again the line says so and nothing can be pressed`() {
        show(SearchSamples.retrying)

        compose.onNode(hasText("Trying again")).assertExists()
        compose.onNodeWithTag("search:retry").assertDoesNotExist()
    }

    @Test
    fun `when every catalog answered there is no line about it`() {
        show(SearchSamples.found)

        compose.onNodeWithTag("search:missed").assertDoesNotExist()
    }

    @Test fun nothingFoundWithDidYouMean() = show(SearchSamples.didYouMean, "phone-search-did-you-mean")

    /** On the warm white paper with Azure: every word reads, the chosen segment is Azure's soft tint. */
    @Test
    fun foundOnPaper() =
        show(SearchSamples.foundWithSeries, "phone-search-found-paper-azure", Paper.Paper, Accent.Azure)

    @Test fun recentOnPaper() = show(SearchSamples.recent, "phone-search-recent-paper-azure", Paper.Paper, Accent.Azure)

    @Test
    fun didYouMeanOnPaper() =
        show(SearchSamples.didYouMean, "phone-search-did-you-mean-paper-azure", Paper.Paper, Accent.Azure)

    @Test
    fun missedOnPaper() = show(SearchSamples.moviesMissed, "phone-search-missed-paper-azure", Paper.Paper, Accent.Azure)

    /** On Ink with Teal: the chosen segment takes Teal's tint and its words. */
    @Test fun foundWithTeal() = show(SearchSamples.foundWithSeries, "phone-search-found-teal", accent = Accent.Teal)

    @Test
    fun `only the movies show once Movies is chosen`() {
        show(SearchSamples.foundWithSeries)

        compose
            .onNode(hasText("Movies") and hasAnyAncestor(hasTestTag("search:filter")), useUnmergedTree = true)
            .performClick()
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()

        compose.onNodeWithTag("search:movies").assertExists()
        compose.onNodeWithTag("search:series").assertDoesNotExist()
        captureWindow("phone-search-found-movies-only")
    }

    /** The screen over a state the test changes, as the ViewModel's would arrive. */
    private fun showLive(start: SearchUiState): (SearchUiState) -> Unit {
        var state by mutableStateOf(start)
        showOnPoco { VelvetTheme(FormFactor.Phone) { SearchPhoneScreen(state, actions) } }
        compose.waitForIdle()
        return { state = it }
    }

    @Test
    fun `a state that lags behind fast typing never takes letters back`() {
        val answer = showLive(SearchSamples.hint)
        val field = compose.onNodeWithTag("search:field")

        field.performTextInput("s")
        field.performTextInput("e")
        compose.waitForIdle()
        // The ViewModel's state answers the first letter only now, after the second was typed.
        answer(SearchSamples.hint.copy(query = "s"))
        compose.waitForIdle()

        field.assertTextEquals("se")
    }

    @Test
    fun `a recent search chosen elsewhere fills the field, even one typed before`() {
        val answer = showLive(SearchSamples.hint)
        val field = compose.onNodeWithTag("search:field")
        field.performTextInput("dune")
        compose.waitForIdle()
        answer(SearchSamples.hint.copy(query = "dune"))
        compose.onNodeWithTag("search:clear").performClick()
        compose.waitForIdle()
        answer(SearchSamples.hint)
        compose.waitForIdle()

        answer(SearchSamples.hint.copy(query = "dune"))
        compose.waitForIdle()

        field.assertTextEquals("dune")
    }

    @Test
    fun `typing goes to the ViewModel`() {
        show(SearchSamples.hint)

        compose.onNodeWithTag("search:field").performTextInput("dune")
        compose.waitForIdle()

        assertEquals("query:dune", actions.calls.last())
    }

    @Test
    fun `the clear button empties the field and tells the ViewModel`() {
        show(SearchSamples.found)

        compose.onNodeWithTag("search:clear").performClick()
        compose.waitForIdle()

        assertEquals(true, "clear" in actions.calls)
    }

    @Test
    fun `a result and the top result open their title`() {
        show(SearchSamples.found)

        compose.onNodeWithTag("search:top").performClick()
        compose.onNodeWithTag("search:result:tt2").performClick()

        assertEquals(listOf("open:tt1", "open:tt2"), actions.calls.filter { it.startsWith("open") })
    }

    @Test
    fun `holding a result or the top result's poster opens its menu`() {
        show(SearchSamples.found)

        compose.onNodeWithTag("search:top").performTouchInput { longClick() }
        compose.onNodeWithTag("search:result:tt2").performTouchInput { longClick() }

        assertEquals(listOf("longPress:tt1", "longPress:tt2"), actions.calls.filter { it.startsWith("longPress") })
    }

    @Test
    fun `the top result plays, and goes into My List`() {
        show(SearchSamples.found)

        compose.onNodeWithTag("search:play").performClick()
        compose.onNodeWithTag("search:my-list").performClick()

        assertEquals(listOf("play:tt1", "toggleTopList"), actions.calls.filter { !it.startsWith("query") })
    }

    @Test
    fun `a recent search is chosen, forgotten by holding it, or all cleared`() {
        show(SearchSamples.recent)

        compose.onNodeWithTag("search:recent:harbour").performClick()
        compose.onNodeWithTag("search:recent:night desk").performTouchInput { longClick() }
        compose.onNodeWithTag("search:clear-recent").performClick()

        assertEquals(
            listOf("recent:harbour", "forget:night desk", "clearRecent"),
            actions.calls.filter { !it.startsWith("query") },
        )
    }

    @Test
    fun `what was probably meant is searched with a tap`() {
        show(SearchSamples.didYouMean)

        compose.onNodeWithTag("search:suggestion:slow current").performClick()

        assertEquals("query:slow current", actions.calls.last())
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
        val PhoneTabs = persistentListOf(TopDestination.Home, TopDestination.Search, TopDestination.Library)
    }
}
