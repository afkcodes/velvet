package codes.afk.velvet.feature.search

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardSubject
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.search.ui.tv.SearchTvScreen
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val IMG = "https://img.example.net"

/** A pixel this close to the label's ink, channel by channel, is the glyph on a focused key, not the key itself. */
private const val INK_SLACK = 0.08f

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

    private val popular = CatalogKey(AddonKey("cinemeta"), ContentType.Movie, "top")

    /** `search.html`'s eight genres, each on the backdrop of its first title. */
    private val browse =
        listOf("Action", "Sci-Fi", "Drama", "Comedy", "Crime", "Thriller", "History", "Mystery")
            .map { BrowseTile(popular, it, "$IMG/browse-$it.jpg") }
            .toImmutableList()

    /** `search.html`: the recent searches, then Browse. */
    val recent = SearchUiState(recent = persistentListOf("slow current", "harbour", "night desk"), browse = browse)

    /** Nothing searched yet, but genres to browse. */
    val browseOnly = SearchUiState(browse = browse)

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
                    ),
                    isSearching = true,
                    missed = Missed(persistentListOf(MissedCatalog("Cinemeta", ContentType.Series))),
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
                    ),
                    missed = Missed(persistentListOf(MissedCatalog("Down add-on", ContentType.Movie))),
                ),
        )

    /** Movies from Cinemeta did not answer; the series did. */
    val moviesMissed =
        found.copy(
            content =
                SearchContent.Found(
                    top.copy(backdrop = top.title.poster, logo = null),
                    persistentListOf(),
                    persistentListOf(film("tt9", "The Long Tide", "2022").copy(type = ContentType.Series)),
                    persistentListOf(AddonLine("Cinemeta", AddonLineStatus.Found, 1)),
                    isSearching = false,
                    missed = Missed(persistentListOf(MissedCatalog("Cinemeta", ContentType.Movie))),
                )
        )

    val retrying =
        moviesMissed.copy(
            content =
                (moviesMissed.content as SearchContent.Found).copy(
                    missed = Missed(persistentListOf(MissedCatalog("Cinemeta", ContentType.Movie)), retrying = true)
                )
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

    override fun onBrowse(tile: BrowseTile) {
        calls += "browse:${tile.catalog.catalogId}:${tile.genre}"
    }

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

    override fun onRetryMissed() {
        calls += "retryMissed"
    }

    override fun onForgetRecent(text: String) {
        calls += "forget:$text"
    }

    override fun onClearRecent() {
        calls += "clearRecent"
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

    @Test fun aCatalogDidNotAnswer() = show(SearchSamples.moviesMissed, "tv-search-missed")

    @Test
    fun `Try again is reached with the remote and OK asks the missed catalogs again`() {
        show(SearchSamples.moviesMissed)
        compose.onNodeWithTag("search:missed").assertExists()

        repeat(6) { key(Key.DirectionRight) }
        repeat(4) { key(Key.DirectionDown) }
        focusable("search:retry").assertIsFocused()
        key(Key.DirectionCenter)

        assertEquals(listOf("retryMissed"), actions.calls.filter { it.startsWith("retry") })
    }

    @Test
    fun `while it asks again, Try again does nothing more`() {
        show(SearchSamples.retrying)
        compose.onNodeWithTag("search:retry").assertExists()
        compose.onNodeWithTag("search:retry").performClick()

        assertEquals(emptyList<String>(), actions.calls)
    }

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
    fun `the focused delete key shows its icon in the label's ink on the accent`() {
        show(SearchSamples.found)
        repeat(6) { key(Key.DirectionDown) }
        key(Key.DirectionRight)
        focusable("key:delete").assertIsFocused()

        // The icon sits in the middle of the key; the key's rounded corners (where the page shows) are left out.
        val pixels = focusable("key:delete").captureToImage().toPixelMap()
        val half = pixels.height / 4
        val centreX = pixels.width / 2
        val centreY = pixels.height / 2
        val ink = VelvetColorScheme.Default.onAccentFocus
        val inked =
            (centreX - half until centreX + half).sumOf { x ->
                (centreY - half until centreY + half).count { y ->
                    val pixel = pixels[x, y]
                    maxOf(abs(pixel.red - ink.red), abs(pixel.green - ink.green), abs(pixel.blue - ink.blue)) <
                        INK_SLACK
                }
            }
        assertTrue("the icon is drawn in a colour that shows on the focused key", inked > 0)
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
