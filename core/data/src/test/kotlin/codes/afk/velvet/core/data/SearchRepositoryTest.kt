package codes.afk.velvet.core.data

import app.cash.turbine.test
import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.addons.AddonTimeouts
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogExtra
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.WatchlistItem
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.FakeRecentSearchesStore
import codes.afk.velvet.core.testing.catalogDefinition
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy and runCurrent drive the debounce
@RunWith(RobolectricTestRunner::class)
class SearchRepositoryTest {
    // A search add-on whose movie catalog misses its deadline still answers, with its series alone (see searchOne), so
    // the first request of a cold test JVM, slow on a loaded machine, must not run into the 5 s default (issue 15).
    private val harness = Harness(AddonTimeouts(catalog = 60.seconds, search = 60.seconds))
    private val addons = FakeAddonRepository()
    private val recents = FakeRecentSearchesStore()
    private lateinit var repository: DefaultSearchRepository

    @Before
    fun setUp() {
        harness.start()
        repository = searchRepository(harness.client)
    }

    private fun searchRepository(client: AddonClient) =
        DefaultSearchRepository(
            addons,
            client,
            recents,
            harness.database.catalogs,
            harness.database.watchlist,
            harness.database.progress,
        )

    @After fun tearDown() = harness.stop()

    private fun searchable(type: ContentType) =
        CatalogDefinition(type, "top", "Popular", listOf(CatalogExtra("search", false, emptyList())))

    /** An add-on with a search catalog for movies and series, installed. */
    private fun searchableAddon(name: String): Addon =
        harness.addon(name, catalogs = listOf(searchable(ContentType.Movie), searchable(ContentType.Series))).also {
            addons.install(it)
        }

    private fun titles(name: String, type: String, vararg ids: String, path: String = "dune") {
        val body =
            """{"metas":[${ids.joinToString(",") { """{"id":"$it","type":"$type","name":"${nameOf(it)}"}""" }}]}"""
        harness.route("/$name/catalog/$type/top/search=$path.json", body)
    }

    private fun nameOf(id: String) = id.replace('_', ' ')

    private suspend fun resultsFor(query: String): SearchState =
        repository.results(flowOf(query)).first { it !is SearchState.Results || !it.isSearching }

    private fun SearchState.results() = this as SearchState.Results

    @Test
    fun `suggestions come from the recent searches and the titles the viewer has met`() = runBlocking {
        recents.update { listOf("dune prophecy") }
        harness.database.watchlist.put(
            WatchlistItem(ContentType.Series, "tt1", "Severance", null, harness.clock.instant())
        )

        assertEquals(listOf("dune prophecy", "dune"), repository.suggestions("dune prophcy"))
        assertEquals("severance", repository.suggestions("severence").first())
        assertEquals(emptyList<String>(), repository.suggestions("qqqqqq"))
    }

    @Test
    fun `an empty or one-letter query is idle at once and asks nobody`() = runBlocking {
        searchableAddon("cinemeta")

        assertEquals(SearchState.Idle, resultsFor(""))
        assertEquals(SearchState.Idle, resultsFor("  d "))
        assertEquals(0, harness.requested.size)
    }

    @Test
    fun `titles of both types are merged, with the best match on top`() = runBlocking {
        searchableAddon("cinemeta")
        titles("cinemeta", "movie", "Dune", "Dune_Part_Two")
        titles("cinemeta", "series", "Dune_Prophecy")

        val results = resultsFor("dune").results()

        assertEquals(listOf("Dune", "Dune_Part_Two"), results.movies.map { it.id })
        assertEquals(listOf("Dune_Prophecy"), results.series.map { it.id })
        assertEquals("Dune", results.top?.id)
        assertEquals(false, results.isSearching)
    }

    @Test
    fun `an exact name beats the first result as the top result`() = runBlocking {
        searchableAddon("cinemeta")
        titles("cinemeta", "movie", "Dune_Part_Two", "Dune")
        titles("cinemeta", "series", "Other")

        assertEquals("Dune", resultsFor("dune").results().top?.id)
    }

    @Test
    fun `with no exact match the first movie is on top, else the first series`() = runBlocking {
        searchableAddon("cinemeta")
        titles("cinemeta", "movie", "Dune_Part_Two")
        titles("cinemeta", "series", "Dune_Prophecy")
        assertEquals("Dune_Part_Two", resultsFor("dune").results().top?.id)

        harness.route("/cinemeta/catalog/movie/top/search=dune.json", """{"metas":[]}""")
        assertEquals("Dune_Prophecy", resultsFor("dune").results().top?.id)
    }

    @Test
    fun `two add-ons are merged by rank and a title both list appears once`() = runBlocking {
        searchableAddon("a")
        searchableAddon("b")
        titles("a", "movie", "A1", "A2", "Shared")
        titles("b", "movie", "B1", "Shared", "B3")
        titles("a", "series")
        titles("b", "series")

        val movies = resultsFor("dune").results().movies.map { it.id }

        assertEquals(listOf("A1", "B1", "A2", "Shared", "B3"), movies)
    }

    @Test
    fun `each add-on is reported as found, unable to search, or not answering`() = runBlocking {
        searchableAddon("cinemeta")
        titles("cinemeta", "movie", "Dune")
        titles("cinemeta", "series")
        addons.install(harness.addon("samples", catalogs = listOf(catalogDefinition())))
        searchableAddon("broken") // answers 404 to everything
        addons.install(harness.addon("streams-only", resources = listOf(ResourceKind.Stream)))

        val lines = resultsFor("dune").results().addons

        assertEquals(
            listOf(
                AddonSearch("cinemeta", AddonSearchStatus.Found(1)),
                AddonSearch("samples", AddonSearchStatus.CannotSearch),
                AddonSearch("broken", AddonSearchStatus.DidNotAnswer),
            ),
            lines,
        )
    }

    @Test
    fun `an add-on that is slow is still searching while the others are shown`() = runBlocking {
        searchableAddon("fast")
        searchableAddon("slow")
        titles("fast", "movie", "Dune")
        titles("fast", "series")
        harness.route("/slow/catalog/movie/top/search=dune.json", """{"metas":[]}""", delayMillis = 800)
        harness.route("/slow/catalog/series/top/search=dune.json", """{"metas":[]}""", delayMillis = 800)

        repository.results(flowOf("dune")).test {
            val partial = awaitItem().results()
            assertEquals(true, partial.isSearching)
            assertEquals(AddonSearchStatus.Searching, partial.addons.first { it.addonName == "slow" }.status)
            val done = awaitMatching { !(it as SearchState.Results).isSearching }.results()
            assertEquals(AddonSearchStatus.Found(0), done.addons.first { it.addonName == "slow" }.status)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `nothing found anywhere is an empty result, not a failure`() = runBlocking {
        searchableAddon("cinemeta")
        titles("cinemeta", "movie", path = "zzz")
        titles("cinemeta", "series", path = "zzz")

        val results = resultsFor("zzz").results()

        assertTrue(results.isEmpty)
        assertNull(results.top)
    }

    private val dune = """{"metas":[{"id":"Dune","type":"movie","name":"Dune"}]}"""
    private val duneSeries = """{"metas":[{"id":"Dune_Prophecy","type":"series","name":"Dune Prophecy"}]}"""

    /** Cinemeta's movie catalog does not answer; its series catalog does. Time is the test's, answers are inline. */
    private fun TestScope.moviesMissing(): VirtualHttp {
        searchableAddon("cinemeta")
        return VirtualHttp(
            UnconfinedTestDispatcher(testScheduler),
            mutableMapOf("/cinemeta/catalog/series/top/search=dune.json" to duneSeries),
        )
    }

    private suspend fun SearchRepository.settled(query: String) =
        results(flowOf(query)).first { it is SearchState.Results && !it.isSearching }.results()

    @Test
    fun `a catalog that did not answer is named, and the others' titles stay`() = runTest {
        val search = searchRepository(moviesMissing().client)

        val results = search.settled("dune")

        assertEquals(listOf("Dune_Prophecy"), results.series.map { it.id })
        assertEquals(emptyList<String>(), results.movies.map { it.id })
        assertEquals(listOf(ContentType.Movie), results.missed.map { it.catalog.type })
        assertEquals(listOf("cinemeta"), results.missed.map { it.addon.manifest.name })
    }

    @Test
    fun `an add-on whose every catalog failed misses them all`() = runTest {
        searchableAddon("cinemeta")
        val search = searchRepository(VirtualHttp(UnconfinedTestDispatcher(testScheduler), mutableMapOf()).client)

        val results = search.settled("dune")

        assertEquals(listOf(ContentType.Movie, ContentType.Series), results.missed.map { it.catalog.type })
        assertTrue(results.isEmpty)
    }

    @Test
    fun `an empty answer is an answer, not a miss`() = runTest {
        searchableAddon("cinemeta")
        val routes =
            mutableMapOf(
                "/cinemeta/catalog/movie/top/search=zzz.json" to """{"metas":[]}""",
                "/cinemeta/catalog/series/top/search=zzz.json" to """{"metas":[]}""",
            )
        val search = searchRepository(VirtualHttp(UnconfinedTestDispatcher(testScheduler), routes).client)

        assertEquals(emptyList<MissedCatalog>(), search.settled("zzz").missed)
    }

    @Test
    fun `trying again asks only the catalog that failed and joins its titles`() = runTest {
        val http = moviesMissing()
        val search = searchRepository(http.client)
        val first = search.settled("dune")
        http.routes["/cinemeta/catalog/movie/top/search=dune.json"] = dune

        val again = search.retry(first)

        assertEquals(listOf("Dune"), again.movies.map { it.id })
        assertEquals(listOf("Dune_Prophecy"), again.series.map { it.id })
        assertEquals("Dune", again.top?.id)
        assertEquals(emptyList<MissedCatalog>(), again.missed)
        assertEquals(2, http.requestsTo("/cinemeta/catalog/movie/top/search=dune.json"))
        assertEquals(1, http.requestsTo("/cinemeta/catalog/series/top/search=dune.json"))
    }

    @Test
    fun `a catalog that fails again is still missed`() = runTest {
        val http = moviesMissing()
        val search = searchRepository(http.client)

        val again = search.retry(search.settled("dune"))

        assertEquals(listOf(ContentType.Movie), again.missed.map { it.catalog.type })
        assertEquals(listOf("Dune_Prophecy"), again.series.map { it.id })
        assertEquals(1, http.requestsTo("/cinemeta/catalog/series/top/search=dune.json"))
    }

    @Test
    fun `typing quickly searches only the settled query`() = runTest {
        // Virtual end to end (issue 19): the typing is a cold flow on the test clock, and the add-on's answers come
        // from VirtualHttp on this thread, so a loaded machine cannot change what is asked or when.
        searchableAddon("cinemeta")
        val http =
            VirtualHttp(
                UnconfinedTestDispatcher(testScheduler),
                routes =
                    mutableMapOf(
                        "/cinemeta/catalog/movie/top/search=dune.json" to
                            """{"metas":[{"id":"Dune","type":"movie","name":"Dune"}]}""",
                        "/cinemeta/catalog/series/top/search=dune.json" to """{"metas":[]}""",
                    ),
            )
        val typing = flow {
            emit("du")
            delay(100)
            emit("dun")
            delay(100)
            emit("dune")
            awaitCancellation()
        }

        searchRepository(http.client).results(typing).test {
            advanceTimeBy(100 + 100 + SearchRepository.DEBOUNCE_MILLIS + 1)
            runCurrent()
            val settled = awaitMatching { it is SearchState.Results && !it.isSearching }
            assertEquals(listOf("Dune"), settled.results().movies.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(0, http.requestsTo("/cinemeta/catalog/movie/top/search=du.json"))
        assertEquals(0, http.requestsTo("/cinemeta/catalog/movie/top/search=dun.json"))
        assertEquals(1, http.requestsTo("/cinemeta/catalog/movie/top/search=dune.json"))
    }

    @Test
    fun `a new query cancels the old search and clearing the field goes back to idle`() = runBlocking {
        searchableAddon("cinemeta")
        harness.route(
            "/cinemeta/catalog/movie/top/search=slow.json",
            """{"metas":[{"id":"S","type":"movie","name":"S"}]}""",
            delayMillis = 1_500,
        )
        harness.route("/cinemeta/catalog/series/top/search=slow.json", """{"metas":[]}""", delayMillis = 1_500)
        titles("cinemeta", "movie", "Dune")
        titles("cinemeta", "series")
        val typed = MutableSharedFlow<String>()
        val settle = SearchRepository.DEBOUNCE_MILLIS + 100

        repository.results(typed).test {
            typed.emit("slow")
            delay(settle)
            typed.emit("dune")
            val shown = awaitMatching { it is SearchState.Results && it.query == "dune" && !it.isSearching }.results()
            assertEquals(listOf("Dune"), shown.movies.map { it.id })

            typed.emit("")
            assertEquals(SearchState.Idle, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `recent searches keep the newest first, without repeats, up to the cap`() = runBlocking {
        repeat(12) { repository.remember("query $it") }
        repository.remember("QUERY 5")

        val recent = repository.recent.first()

        assertEquals("QUERY 5", recent.first())
        assertEquals(SearchRepository.MAX_RECENT, recent.size)
        assertEquals(1, recent.count { it.equals("query 5", ignoreCase = true) })
    }

    @Test
    fun `a query that is too short is not remembered`() = runBlocking {
        repository.remember(" d ")

        assertEquals(emptyList<String>(), repository.recent.first())
    }

    @Test
    fun `one recent search can be forgotten and all of them cleared`() = runBlocking {
        repository.remember("dune")
        repository.remember("arrival")

        repository.forget("DUNE")
        assertEquals(listOf("arrival"), repository.recent.first())

        assertSuccess(repository.clearRecent())
        assertEquals(emptyList<String>(), repository.recent.first())
    }

    @Test
    fun `a recent search that can't be written is a storage error`() = runBlocking {
        recents.failWith = IOException("disk full")

        assertEquals(DomainError.Storage, repository.remember("dune").error())
    }
}
