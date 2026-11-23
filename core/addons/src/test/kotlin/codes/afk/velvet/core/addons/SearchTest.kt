package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.network.HttpFetcher
import codes.afk.velvet.core.network.createHttpClient
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Which add-ons can be searched, and what asking them returns: real HTTP against MockWebServer. */
class SearchTest {
    private val server = MockWebServer()
    private val routes = ConcurrentHashMap<String, MockResponse>()
    private val requested = mutableListOf<String>()
    private val client = AddonClient(HttpFetcher(createHttpClient("test", RecordingLogger()), Dispatchers.IO))

    @Before
    fun setUp() {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    synchronized(requested) { requested += request.url.encodedPath }
                    return routes[request.url.encodedPath] ?: MockResponse.Builder().code(500).build()
                }
            }
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun cinemeta(): Addon =
        Addon(
            checkNotNull(AddonUrl.parse(server.url("/cinemeta/manifest.json").toString())),
            manifestFrom("cinemeta-manifest.json"),
        )

    private fun answer(path: String, body: String) {
        routes[path] = MockResponse.Builder().code(200).body(body).build()
    }

    private suspend fun search(addons: List<Addon>, query: String) = client.searchAddons(addons, query).last()

    private fun Outcome<SearchAnswer>.titles(): List<String> = (this as Outcome.Success).value.titles.map { it.name }

    @Test
    fun `an add-on is searchable through its movie and series catalogs that take the search extra`() {
        assertEquals(
            listOf("top" to "movie", "top" to "series"),
            cinemeta().searchCatalogs().map { it.id to it.type.value },
        )
    }

    @Test
    fun `a catalog that needs another extra, or has no search, cannot be asked a bare query`() {
        val ids = cinemeta().searchCatalogs().map { it.id }

        assertTrue("year" !in ids && "imdbRating" !in ids && "last-videos" !in ids)
    }

    @Test
    fun `an add-on with no search catalog is not asked and not in the answer`() = runBlocking {
        val sampleOnly = addon("samples")

        val result = search(listOf(sampleOnly), "dune")

        assertTrue(result.isComplete)
        assertEquals(emptyList<Any>(), result.answered)
        assertEquals(emptyList<String>(), synchronized(requested) { requested.toList() })
    }

    @Test
    fun `both the movie and the series catalog are asked with the query`() = runBlocking {
        answer("/cinemeta/catalog/movie/top/search=dune.json", fixture("cinemeta-catalog-search-dune.json"))
        answer(
            "/cinemeta/catalog/series/top/search=dune.json",
            """{"metas":[{"id":"tt1","type":"series","name":"Dune Series"}]}""",
        )

        val result = search(listOf(cinemeta()), "dune").answered.single().outcome

        assertEquals(listOf("Dune", "Dune: Part Two", "Dune"), result.titles().take(3))
        assertEquals("Dune Series", result.titles().last())
    }

    @Test
    fun `a query is sent percent-encoded`() = runBlocking {
        answer(
            "/cinemeta/catalog/movie/top/search=denis%20villeneuve.json",
            fixture("cinemeta-catalog-search-person.json"),
        )
        answer("/cinemeta/catalog/series/top/search=denis%20villeneuve.json", """{"metas":[]}""")

        val result = search(listOf(cinemeta()), "denis villeneuve").answered.single().outcome

        assertEquals(5, result.titles().size)
    }

    @Test
    fun `Cinemeta finds a director's films but names no person, so a search shows titles only`() = runBlocking {
        // Recorded from Cinemeta's real answer to "denis villeneuve": plain titles, no director, cast or person link.
        answer(
            "/cinemeta/catalog/movie/top/search=denis%20villeneuve.json",
            fixture("cinemeta-catalog-search-person.json"),
        )
        answer("/cinemeta/catalog/series/top/search=denis%20villeneuve.json", """{"metas":[]}""")

        val titles =
            (search(listOf(cinemeta()), "denis villeneuve").answered.single().outcome as Outcome.Success).value.titles

        assertEquals("Dune: Part Two", titles.first().name)
        assertTrue(fixture("cinemeta-catalog-search-person.json").contains("\"links\": []"))
        assertTrue(
            "a person would need a field the answer does not have",
            !fixture("cinemeta-catalog-search-person.json").contains("director"),
        )
    }

    @Test
    fun `one catalog failing still gives the titles of the other`() = runBlocking {
        answer("/cinemeta/catalog/movie/top/search=dune.json", fixture("cinemeta-catalog-search-dune.json"))

        val result = search(listOf(cinemeta()), "dune").answered.single().outcome

        assertEquals(3, result.titles().size)
        assertEquals(listOf("series"), (result as Outcome.Success).value.missed.map { it.type.value })
    }

    @Test
    fun `a catalog with matches or without answered, so nothing is missed`() = runBlocking {
        answer("/cinemeta/catalog/movie/top/search=dune.json", fixture("cinemeta-catalog-search-dune.json"))
        answer("/cinemeta/catalog/series/top/search=dune.json", """{"metas":[]}""")

        val result = search(listOf(cinemeta()), "dune").answered.single().outcome

        assertEquals(emptyList<Any>(), (result as Outcome.Success).value.missed)
    }

    @Test
    fun `asking again asks only the catalogs given`() = runBlocking {
        answer(
            "/cinemeta/catalog/series/top/search=dune.json",
            """{"metas":[{"id":"tt1","type":"series","name":"Dune Series"}]}""",
        )
        val addon = cinemeta()

        val result = client.searchCatalogs(addon, addon.searchCatalogs().filter { it.type.value == "series" }, "dune")

        assertEquals(listOf("Dune Series"), result.titles())
        assertEquals(
            listOf("/cinemeta/catalog/series/top/search=dune.json"),
            synchronized(requested) { requested.toList() },
        )
    }

    @Test
    fun `every catalog failing is a failure of the add-on`() = runBlocking {
        val result = search(listOf(cinemeta()), "dune").answered.single().outcome

        assertTrue(result is Outcome.Failure)
        assertTrue((result as Outcome.Failure).error is DomainError.Http)
    }

    @Test
    fun `a catalog with no match is an empty answer, not a failure`() = runBlocking {
        answer("/cinemeta/catalog/movie/top/search=zzz.json", """{"metas":[]}""")
        answer("/cinemeta/catalog/series/top/search=zzz.json", """{"metas":[]}""")

        val result = search(listOf(cinemeta()), "zzz").answered.single().outcome

        assertEquals(emptyList<String>(), result.titles())
    }
}
