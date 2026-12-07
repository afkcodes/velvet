package codes.afk.velvet.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardSubject
import codes.afk.velvet.core.testing.Edge
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.testing.tapJustInsideTheTarget
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.PhoneTabBar
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.library.ui.phone.LibraryPhoneScreen
import codes.afk.velvet.feature.library.ui.tv.LibraryTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/** A [LibraryActions] that writes down what the screen asked for. */
internal class RecordingActions : LibraryActions {
    override fun onLongPress(subject: CardSubject) {
        calls += "longPress:${subject.title.id}"
        subjects += subject
    }

    /** The cards long-pressed, in order. */
    val subjects = mutableListOf<CardSubject>()

    override fun onMenuAction(action: CardAction) {
        calls += "menuAction:${action::class.simpleName}"
    }

    override fun onDismissMenu() {
        calls += "dismissMenu"
    }

    val calls = mutableListOf<String>()

    override fun onSelectList(list: LibraryList) {
        calls += "list:${list.name}"
    }

    override fun onNextFilter() {
        calls += "filter"
    }

    override fun onNextSort() {
        calls += "sort"
    }

    override fun onSelectFilter(filter: LibraryFilter) {
        calls += "filter:${filter.name}"
    }

    override fun onResume(card: ContinueCardModel) {
        calls += "resume:${card.videoId}"
    }

    override fun onOpen(poster: LibraryPoster) {
        calls += "open:${poster.id}"
    }

    override fun onRemoveFromWatchlist(poster: LibraryPoster) {
        calls += "remove:${poster.id}"
    }
}

private val TvBar =
    persistentListOf(
        TopDestination.Home,
        TopDestination.Movies,
        TopDestination.Series,
        TopDestination.Library,
        TopDestination.Search,
        TopDestination.Settings,
    )

/**
 * Every state of the Library on the phone at the size its mock is drawn for (the POCO: 393 x 873 dp, its insets, live
 * glass), under the app's tab bar; and touch.
 */
class LibraryPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(
        state: LibraryUiState,
        name: String? = null,
        paper: Paper = Paper.Ink,
        accent: Accent = Accent.Scarlet,
    ) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone, paper, accent) {
                val pages = rememberBackdrop()
                Box(Modifier.fillMaxSize()) {
                    LibraryPhoneScreen(state, actions, Modifier.backdropSource(pages))
                    PhoneTabBar(PhoneTabs, TopDestination.Library, {}, pages, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        if (name != null) captureWindow(name)
    }

    @Test fun myList() = show(LibrarySamples.phone, "phone-library")

    /** A larger system font: the rows grow with their text, so nothing runs into what is under it (issue #31). */
    @Test @Config(fontScale = 1.3f) fun largeFont130() = show(LibrarySamples.phone, "phone-library-font-130")

    @Test @Config(fontScale = 2f) fun largeFont200() = show(LibrarySamples.phone, "phone-library-font-200")

    @Test
    @Config(fontScale = 2f)
    fun `at 200 percent the captions of Continue Watching end above the My List heading`() {
        show(LibrarySamples.phone)

        val captions =
            listOf("Slow Current", "S2, E3 · 31 min left").map {
                compose
                    .onNode(
                        hasText(it) and hasAnyAncestor(hasTestTag("library:continue:tt1:2:3")),
                        useUnmergedTree = true,
                    )
                    .fetchSemanticsNode()
                    .boundsInRoot
                    .bottom
            }
        val heading = compose.onNode(hasText("My List"), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        assertTrue("captions end at ${captions.max()}, My List starts at $heading", captions.max() <= heading)
    }

    @Test fun myListWithNothingBeingWatched() = show(LibrarySamples.watchlistFull, "phone-library-no-continue")

    @Test fun sortedByTitle() = show(LibrarySamples.sortedByTitle, "phone-library-by-title")

    @Test fun seriesOnly() = show(LibrarySamples.seriesOnly, "phone-library-series")

    @Test fun loading() = show(LibrarySamples.loading, "phone-library-loading")

    @Test fun emptyWatchlist() = show(LibrarySamples.emptyWatchlist, "phone-library-empty")

    @Test fun emptyWhileWatching() = show(LibrarySamples.emptyMyListWhileWatching, "phone-library-empty-continue")

    @Test fun emptyBecauseOfTheFilter() = show(LibrarySamples.emptyFiltered, "phone-library-empty-filtered")

    /** On the warm white paper with Azure: every word reads, the chosen filter is Azure's soft tint. */
    @Test fun myListOnPaper() = show(LibrarySamples.phone, "phone-library-paper-azure", Paper.Paper, Accent.Azure)

    @Test
    fun emptyOnPaper() =
        show(LibrarySamples.emptyFiltered, "phone-library-empty-filtered-paper-azure", Paper.Paper, Accent.Azure)

    /** On Ink with Teal: the chosen filter takes Teal's tint and its words. */
    @Test fun seriesOnlyWithTeal() = show(LibrarySamples.seriesOnly, "phone-library-series-teal", accent = Accent.Teal)

    @Test
    fun scrolled() {
        show(LibrarySamples.phone)
        compose.onNodeWithTag("library:grid").performScrollToIndex(LAST_POSTER)
        compose.mainClock.advanceTimeBy(STRIP_SETTLED_MILLIS)
        compose.waitForIdle()
        captureWindow("phone-library-scrolled")
    }

    @Test
    fun `the choice, the order, a still and a poster call their actions`() {
        show(LibrarySamples.phone)

        compose
            .onNode(hasText("Movies") and hasAnyAncestor(hasTestTag("library:filter")), useUnmergedTree = true)
            .performClick()
        compose.onNodeWithTag("library:sort").performClick()
        compose.onNodeWithTag("library:continue:tt1:2:3").performClick()
        compose.onNodeWithTag("library:poster:tt2").performClick()

        assertEquals(listOf("filter:Movies", "sort", "resume:tt1:2:3", "open:tt2"), actions.calls)
    }

    @Test
    fun `the order, drawn about 20 tall, answers a thumb in 48`() {
        show(LibrarySamples.phone)
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("library:sort"), Edge.Top)
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("library:sort"), Edge.Bottom)
        assertEquals(listOf("sort", "sort"), actions.calls)
    }

    @Test
    fun `a long press on a My List poster or a still opens its menu, which offers the removal`() {
        show(LibrarySamples.phone)

        compose.onNodeWithTag("library:poster:tt2").performTouchInput { longClick() }
        compose.onNodeWithTag("library:continue:tt1:2:3").performTouchInput { longClick() }

        // Nothing is taken off the list at once: the menu offers it (CardActions).
        assertEquals(listOf("longPress:tt2", "longPress:tt1"), actions.calls)
        val (poster, still) = actions.subjects
        assertEquals(false, poster.inContinue)
        assertEquals(true, still.inContinue)
        assertNotNull(still.still)
    }

    @Test
    fun `My List says how many titles it shows`() {
        show(LibrarySamples.seriesOnly)
        compose.onNodeWithTag("library:count").assertTextEquals("4 titles")
    }

    private companion object {
        const val LAST_POSTER = 12
        const val STRIP_SETTLED_MILLIS = 500L
        val PhoneTabs = persistentListOf(TopDestination.Home, TopDestination.Search, TopDestination.Library)
    }
}

/** Every state of the Library on TV (960 x 540 dp), and the remote. */
@OptIn(ExperimentalTestApi::class)
class LibraryTvTest : TvScreenshotTest() {
    private val actions = RecordingActions()
    private val selected = mutableListOf<TopDestination>()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(
        state: LibraryUiState,
        name: String? = null,
        paper: Paper = Paper.Ink,
        accent: Accent = Accent.Scarlet,
    ) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv, paper, accent) { LibraryTvScreen(state, TvBar, actions, { selected += it }) }
        }
        compose.waitForIdle()
        if (name != null) capture(name)
    }

    /** The focusable part of a poster: the poster's tag is on the column that holds it and its caption. */
    private fun poster(id: String) = compose.onNode(isFocusable() and hasAnyAncestor(hasTestTag("library:poster:$id")))

    /** A list's segment of the segmented choice, by its place. */
    private fun list(list: LibraryList) =
        compose.onNode(hasTestTag("segment:${list.ordinal}") and hasAnyAncestor(hasTestTag("library:lists")))

    private fun key(first: Key, second: Key? = null) {
        listOfNotNull(first, second).forEach {
            compose.onNodeWithTag("screen:library").performKeyInput { pressKey(it) }
        }
        compose.waitForIdle()
    }

    @Test fun watchlist() = show(LibrarySamples.watchlistFull, "tv-library-watchlist")

    @Test fun continueWatching() = show(LibrarySamples.continueWatching, "tv-library-continue")

    @Test fun watched() = show(LibrarySamples.watched, "tv-library-watched")

    @Test fun loading() = show(LibrarySamples.loading, "tv-library-loading")

    @Test fun emptyWatchlist() = show(LibrarySamples.emptyWatchlist, "tv-library-empty")

    @Test fun emptyBecauseOfTheFilter() = show(LibrarySamples.emptyFiltered, "tv-library-empty-filtered")

    /** On the warm white paper with Azure, and on Ink with Teal: the chosen list takes the accent's tint. */
    @Test
    fun watchlistOnPaper() =
        show(LibrarySamples.watchlistFull, "tv-library-watchlist-paper-azure", Paper.Paper, Accent.Azure)

    @Test
    fun emptyOnPaper() = show(LibrarySamples.emptyWatchlist, "tv-library-empty-paper-azure", Paper.Paper, Accent.Azure)

    @Test
    fun listsInFocusWithTeal() {
        show(LibrarySamples.continueWatching, accent = Accent.Teal)
        key(Key.DirectionUp)
        capture("tv-library-lists-focused-teal")
    }

    @Test
    fun `focus starts on the first poster, and Right moves along the row`() {
        show(LibrarySamples.watchlistFull)
        poster("tt1").assertIsFocused()

        key(Key.DirectionRight)

        poster("tt2").assertIsFocused()
    }

    @Test
    fun `Down from the first row goes to the next row, Up comes back, and Up again reaches the pills`() {
        show(LibrarySamples.watchlistFull)

        key(Key.DirectionDown)
        poster("tt7").assertIsFocused()
        key(Key.DirectionUp, Key.DirectionUp)

        list(LibraryList.Watchlist).assertIsFocused()
    }

    @Test
    fun `OK on a pill chooses the list and OK on a poster opens it`() {
        show(LibrarySamples.watchlistFull)
        key(Key.DirectionUp)
        key(Key.DirectionRight, Key.DirectionCenter)
        assertEquals(listOf("list:Continue"), actions.calls)

        key(Key.DirectionDown, Key.DirectionCenter)
        assertEquals(true, actions.calls.last().startsWith("open:"))
    }

    @Test
    fun `holding OK on a watchlist poster removes it`() {
        show(LibrarySamples.watchlistFull)

        poster("tt1").performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(1_000)
            keyUp(Key.DirectionCenter)
        }

        assertEquals(listOf("remove:tt1"), actions.calls)
    }

    @Test
    fun `Up from the pills reaches the top bar, and Down returns to the selected pill`() {
        show(LibrarySamples.watchlistFull)

        key(Key.DirectionUp, Key.DirectionUp)
        compose.onNodeWithTag("nav:Library").assertIsFocused()

        key(Key.DirectionDown)
        list(LibraryList.Watchlist).assertIsFocused()
    }

    @Test
    fun `the top bar opens the other pages`() {
        show(LibrarySamples.watchlistFull)
        key(Key.DirectionUp, Key.DirectionUp)

        key(Key.DirectionRight)
        key(Key.DirectionRight)
        key(Key.DirectionCenter)

        assertEquals(listOf(TopDestination.Settings), selected)
    }
}
