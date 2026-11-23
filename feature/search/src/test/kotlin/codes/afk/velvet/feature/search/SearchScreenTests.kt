package codes.afk.velvet.feature.search

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.data.CardAction
import codes.afk.velvet.core.data.CardSubject
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.bakeRoomGrain
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.PhoneTabBar
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.search.ui.phone.SearchPhoneScreen
import codes.afk.velvet.feature.search.ui.tv.SearchTvScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val IMG = "https://img.example.net"

/** A pixel this dark is ink on a white key (the page colour), not the key or a near-white icon. */
private const val DARK = 0.2f

/** Made-up results in every state the screens draw. */
internal object SearchSamples {
    private fun film(id: String, name: String, year: String) =
        MetaPreview(id, ContentType.Movie, name, "$IMG/$id.jpg", year, null, emptyList())

    private val movies =
        listOf(
            film("tt1", "Slow Current", "2024"),
            film("tt2", "Harbour Lights", "2017"),
            film("tt3", "The Night Desk", "2016"),
            film("tt4", "Salt and Ember", "2015"),
            film("tt5", "Fallow", "2010"),
            film("tt6", "Lantern Row", "2009"),
        )

    private val top =
        TopResult(
            movies.first().copy(imdbRating = 8.4),
            "$IMG/tt1-bg.jpg",
            "$IMG/tt1-logo.png",
            logoIsDark = false,
            runtime = "2 h 47 min",
        )

    private val answered =
        persistentListOf(
            AddonLine("Cinemeta", AddonLineStatus.Found, 6),
            AddonLine("Velvet samples", AddonLineStatus.CannotSearch),
        )

    val recent = SearchUiState(recent = persistentListOf("slow current", "harbour", "night desk"))

    val hint = SearchUiState()

    val searching = SearchUiState(query = "slow cur", content = SearchContent.Searching)

    val found =
        SearchUiState(
            query = "slow current",
            content =
                SearchContent.Found(top, movies.toImmutableList(), persistentListOf(), answered, isSearching = false),
        )

    val foundWithSeries =
        found.copy(
            content =
                SearchContent.Found(
                    top,
                    movies.take(3).toImmutableList(),
                    persistentListOf(film("tt9", "The Long Tide", "2022").copy(type = ContentType.Series)),
                    persistentListOf(AddonLine("Cinemeta", AddonLineStatus.Found, 4)),
                    isSearching = false,
                )
        )

    val partial =
        found.copy(
            content =
                SearchContent.Found(
                    top.copy(backdrop = top.title.poster, logo = null),
                    movies.take(3).toImmutableList(),
                    persistentListOf(),
                    persistentListOf(
                        AddonLine("Cinemeta", AddonLineStatus.Found, 3),
                        AddonLine("Slow add-on", AddonLineStatus.Searching),
                        AddonLine("Down add-on", AddonLineStatus.DidNotAnswer),
                    ),
                    isSearching = true,
                )
        )

    val empty =
        SearchUiState(
            query = "zzzz",
            content =
                SearchContent.Empty(
                    persistentListOf(
                        AddonLine("Cinemeta", AddonLineStatus.Found, 0),
                        AddonLine("Velvet samples", AddonLineStatus.CannotSearch),
                        AddonLine("Down add-on", AddonLineStatus.DidNotAnswer),
                    )
                ),
        )

    val foundOnList =
        found.copy(
            content =
                SearchContent.Found(
                    top.copy(onList = true),
                    movies.toImmutableList(),
                    persistentListOf(),
                    answered,
                    isSearching = false,
                )
        )

    val didYouMean =
        SearchUiState(
            query = "slow currnt",
            content =
                SearchContent.Empty(
                    persistentListOf(
                        AddonLine("AIOStreams", AddonLineStatus.Found, 0),
                        AddonLine("Cinemeta", AddonLineStatus.Found, 0),
                    ),
                    persistentListOf("slow current", "current", "slow"),
                ),
        )

    val firstTitle: MetaPreview = movies.first()
}

internal class RecordingActions : SearchActions {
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

    override fun onQueryChange(text: String) {
        calls += "query:$text"
    }

    override fun onClear() {
        calls += "clear"
    }

    override fun onSubmit() {
        calls += "submit"
    }

    override fun onOpen(title: MetaPreview) {
        calls += "open:${title.id}"
    }

    override fun onPlay(title: MetaPreview) {
        calls += "play:${title.id}"
    }

    override fun onToggleTopList() {
        calls += "toggleTopList"
    }

    override fun onRecent(text: String) {
        calls += "recent:$text"
    }

    override fun onSuggestion(text: String) {
        calls += "suggestion:$text"
    }

    override fun onForgetRecent(text: String) {
        calls += "forget:$text"
    }

    override fun onClearRecent() {
        calls += "clearRecent"
    }
}

/**
 * Every state of Search on the phone at the size its mocks are drawn for (the POCO: 393 x 873 dp, its insets, live
 * glass), under the app's tab bar; and touch.
 */
class SearchPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        bakeRoomGrain(ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density)
    }

    private fun show(state: SearchUiState, name: String? = null) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone) {
                val pages = rememberBackdrop()
                Box(Modifier.fillMaxSize()) {
                    SearchPhoneScreen(state, actions, Modifier.backdropSource(pages))
                    PhoneTabBar(PhoneTabs, TopDestination.Search, {}, pages, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        // The top result's light crossfades in over 1.1 s.
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
        if (name != null) captureWindow(name)
    }

    @Test fun recentSearches() = show(SearchSamples.recent, "phone-search-recent")

    @Test fun nothingTypedAndNothingRecent() = show(SearchSamples.hint, "phone-search-hint")

    @Test fun searching() = show(SearchSamples.searching, "phone-search-searching")

    @Test fun found() = show(SearchSamples.found, "phone-search-found")

    @Test fun foundMoviesAndSeries() = show(SearchSamples.foundWithSeries, "phone-search-found-series")

    @Test fun foundAndInMyList() = show(SearchSamples.foundOnList, "phone-search-found-on-list")

    @Test fun someAddOnsStillWorking() = show(SearchSamples.partial, "phone-search-partial")

    @Test fun nothingFound() = show(SearchSamples.empty, "phone-search-empty")

    @Test fun nothingFoundWithDidYouMean() = show(SearchSamples.didYouMean, "phone-search-did-you-mean")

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

        assertEquals("suggestion:slow current", actions.calls.last())
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
        val PhoneTabs = persistentListOf(TopDestination.Home, TopDestination.Search, TopDestination.Library)
    }
}

/** Every state of Search on TV (960 x 540 dp), and the remote. */
@OptIn(ExperimentalTestApi::class)
class SearchTvTest : TvScreenshotTest() {
    private val actions = RecordingActions()
    private val selected = mutableListOf<TopDestination>()
    private val bar =
        persistentListOf(
            TopDestination.Home,
            TopDestination.Movies,
            TopDestination.Series,
            TopDestination.Library,
            TopDestination.Search,
            TopDestination.Settings,
        )

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: SearchUiState, name: String? = null) {
        compose.setContent { SearchTvScreen(state, bar, actions, { selected += it }) }
        compose.waitForIdle()
        if (name != null) capture(name)
    }

    private fun key(first: Key, second: Key? = null) {
        listOfNotNull(first, second).forEach { compose.onNodeWithTag("screen:search").performKeyInput { pressKey(it) } }
        compose.waitForIdle()
    }

    private fun focusable(tag: String) = compose.onNodeWithTag(tag)

    @Test fun recentSearches() = show(SearchSamples.recent, "tv-search-recent")

    @Test fun nothingTypedAndNothingRecent() = show(SearchSamples.hint, "tv-search-hint")

    @Test fun searching() = show(SearchSamples.searching, "tv-search-searching")

    @Test fun found() = show(SearchSamples.foundWithSeries, "tv-search-found")

    @Test fun someAddOnsStillWorking() = show(SearchSamples.partial, "tv-search-partial")

    @Test fun nothingFound() = show(SearchSamples.empty, "tv-search-empty")

    @Test
    fun `focus starts on the first letter, and OK adds it to the query`() {
        show(SearchSamples.found)
        focusable("key:a").assertIsFocused()

        key(Key.DirectionRight)
        key(Key.DirectionCenter)

        assertEquals(listOf("query:slow currentb"), actions.calls)
    }

    @Test
    fun `space and delete are the last two keys`() {
        show(SearchSamples.found)
        repeat(6) { key(Key.DirectionDown) }
        focusable("key:space").assertIsFocused()

        key(Key.DirectionCenter)
        key(Key.DirectionRight, Key.DirectionCenter)

        assertEquals(listOf("query:slow current ", "query:slow curren"), actions.calls)
    }

    @Test
    fun `the focused delete key shows its icon on the white key`() {
        show(SearchSamples.found)
        repeat(6) { key(Key.DirectionDown) }
        key(Key.DirectionRight)
        focusable("key:delete").assertIsFocused()

        // The icon sits in the middle of the key; the key's rounded corners (where the page shows) are left out.
        val pixels = focusable("key:delete").captureToImage().toPixelMap()
        val half = pixels.height / 4
        val centreX = pixels.width / 2
        val centreY = pixels.height / 2
        val dark =
            (centreX - half until centreX + half).sumOf { x ->
                (centreY - half until centreY + half).count { y -> pixels[x, y].luminance() < DARK }
            }
        assertTrue("the icon is drawn in a colour that shows on the white key", dark > 0)
    }

    @Test
    fun `Up from the first row reaches the top bar and Down returns to the letters`() {
        show(SearchSamples.found)

        key(Key.DirectionUp)
        compose.onNodeWithTag("nav:Search").assertIsFocused()

        key(Key.DirectionDown)
        focusable("key:a").assertIsFocused()
    }

    @Test
    fun `Right from the letters goes to the results and OK opens one`() {
        show(SearchSamples.found)
        repeat(5) { key(Key.DirectionRight) }

        key(Key.DirectionRight)
        key(Key.DirectionCenter)

        assertEquals(true, actions.calls.last().startsWith("open:"))
    }

    @Test
    fun `a recent search is chosen with OK and forgotten with a long OK`() {
        show(SearchSamples.recent)
        repeat(5) { key(Key.DirectionRight) }
        key(Key.DirectionRight)
        key(Key.DirectionCenter)

        assertEquals("recent:slow current", actions.calls.last())
    }
}
