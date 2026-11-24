package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The parser, against the service's own answers recorded on 2026-11-24 (`fixtures/theintrodb-*.json`). */
class IntroTimingsClientTest {
    private val server = MockWebServer()
    private val client by lazy {
        IntroTimingsClient(HttpFetcher(OkHttpClient(), Dispatchers.IO), server.url("/v4/media").toString())
    }

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun fixture(name: String) =
        checkNotNull(javaClass.getResource("/fixtures/$name")) { "Missing fixture $name" }.readText()

    private fun answer(code: Int, body: String) = server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private fun lookup(imdbId: String = "tt11280740", season: Int = 1, episode: Int = 3) = runBlocking {
        client.episode(imdbId, season, episode)
    }

    private fun segments(outcome: Outcome<EpisodeSegments>) = (outcome as Outcome.Success).value

    @Test
    fun `an episode with an intro gives it, and the next intro the service lists comes after it`() {
        answer(200, fixture("theintrodb-severance-s1e3.json"))

        val found = segments(lookup())

        assertEquals(listOf(TimedSegment(125_200, 203_992), TimedSegment(206_113, 284_905)), found.intro)
        assertEquals(emptyList<TimedSegment>(), found.recap)
    }

    @Test
    fun `a missing start is the start of the video`() {
        answer(200, fixture("theintrodb-office-s1e1.json"))

        assertEquals(listOf(TimedSegment(0, 29_010)), segments(lookup("tt0386676", 1, 1)).intro)
    }

    @Test
    fun `a recap from 0 to 0 is not a timing`() {
        answer(200, fixture("theintrodb-stranger-things-s1e3.json"))

        val found = segments(lookup("tt4574334"))

        assertEquals(listOf(TimedSegment(121_438, 176_101)), found.intro)
        assertEquals(emptyList<TimedSegment>(), found.recap)
    }

    @Test
    fun `an episode with credits only has no intro and no recap`() {
        answer(200, fixture("theintrodb-severance-s1e1.json"))

        assertEquals(EpisodeSegments(emptyList(), emptyList()), segments(lookup(episode = 1)))
    }

    @Test
    fun `a series the service does not know is not found`() {
        answer(404, fixture("theintrodb-not-found.json"))

        assertEquals(Outcome.Failure(DomainError.NotFound), lookup("tt9999999", 1, 1))
    }

    @Test
    fun `a part that ends before it starts is dropped, and one that never ends runs to the end`() {
        answer(
            200,
            """{"intro":[{"start_ms":50,"end_ms":10},{"start_ms":-5,"end_ms":9},{"start_ms":30,"end_ms":null}]}""",
        )

        assertEquals(listOf(TimedSegment(30, null)), segments(lookup()).intro)
    }

    @Test
    fun `an answer that is not json is a parse failure`() {
        answer(200, "<html>")

        assertTrue((lookup() as Outcome.Failure).error is DomainError.Parse)
    }

    @Test
    fun `an id that is not an imdb id is refused without a request`() {
        assertTrue((lookup("tt1:2") as Outcome.Failure).error is DomainError.Parse)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `a lookup sends the ids and nothing else`() {
        answer(200, fixture("theintrodb-severance-s1e3.json"))

        lookup()
        val request = server.takeRequest()

        assertEquals(
            "/v4/media?imdb_id=tt11280740&season=1&episode=3",
            request.url.encodedPath + "?" + request.url.query,
        )
        assertNull(request.headers["Cookie"])
        assertNull(request.headers["Authorization"])
    }
}
