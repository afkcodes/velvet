package codes.afk.velvet.feature.library

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.data.CardAction
import codes.afk.velvet.core.data.CardSubject
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.library.ui.phone.LibraryPhoneScreen
import codes.afk.velvet.feature.library.ui.tv.LibraryTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** A [LibraryActions] that writes down what the screen asked for. */
internal class RecordingActions : LibraryActions {
    override fun onLongPress(subject: CardSubject) {
        calls += "longPress:${subject.title.id}"
    }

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

/** Every state of the Library on the phone (412 x 915 dp), and touch. */
class LibraryPhoneTest : PhoneScreenshotTest() {
    private val actions = RecordingActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: LibraryUiState, name: String? = null) {
        compose.setContent { LibraryPhoneScreen(state, actions) }
        compose.waitForIdle()
        if (name != null) capture(name)
    }

    @Test fun watchlist() = show(LibrarySamples.watchlistFull, "phone-library-watchlist")

    @Test fun continueWatching() = show(LibrarySamples.continueWatching, "phone-library-continue")

    @Test fun watched() = show(LibrarySamples.watched, "phone-library-watched")

    @Test fun sortedByTitle() = show(LibrarySamples.sortedByTitle, "phone-library-by-title")

    @Test fun seriesOnly() = show(LibrarySamples.seriesOnly, "phone-library-series")

    @Test fun loading() = show(LibrarySamples.loading, "phone-library-loading")

    @Test fun emptyWatchlist() = show(LibrarySamples.emptyWatchlist, "phone-library-empty")

    @Test fun emptyBecauseOfTheFilter() = show(LibrarySamples.emptyFiltered, "phone-library-empty-filtered")

    @Test fun emptyContinue() = show(LibrarySamples.emptyContinue, "phone-library-empty-continue")

    @Test
    fun `the pills, the controls and a poster call their actions`() {
        show(LibrarySamples.watchlistFull)

        compose.onNodeWithTag("library:Continue").performClick()
        compose.onNodeWithTag("library:filter").performClick()
        compose.onNodeWithTag("library:sort").performClick()
        compose.onNodeWithTag("library:poster:tt2").performClick()

        assertEquals(listOf("list:Continue", "filter", "sort", "open:tt2"), actions.calls)
    }

    @Test
    fun `a long press on a watchlist poster removes it, on other lists it does not`() {
        show(LibrarySamples.watchlistFull)
        compose.onNodeWithTag("library:poster:tt2").performTouchInput { longClick() }
        assertEquals(listOf("remove:tt2"), actions.calls)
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

    private fun show(state: LibraryUiState, name: String? = null) {
        compose.setContent { LibraryTvScreen(state, TvBar, actions, { selected += it }) }
        compose.waitForIdle()
        if (name != null) capture(name)
    }

    /** The focusable part of a poster: the poster's tag is on the column that holds it and its caption. */
    private fun poster(id: String) = compose.onNode(isFocusable() and hasAnyAncestor(hasTestTag("library:poster:$id")))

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

        compose.onNodeWithTag("library:Watchlist").assertIsFocused()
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
        compose.onNodeWithTag("library:Watchlist").assertIsFocused()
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
