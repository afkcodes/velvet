package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.AiostreamsAccount
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.network.HttpFetcher
import codes.afk.velvet.core.network.createHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

/** Manifest URLs and credentials are secrets: none may show up in any log line, error or `toString`. */
class RedactionTest {
    private val server = MockWebServer()
    private val logger = RecordingLogger()
    private val fetcher = HttpFetcher(createHttpClient("test", logger), Dispatchers.IO)
    private val client = AddonClient(fetcher)
    private val secrets =
        listOf("fake-uuid-1234", "ZmFrZS1jb25maWc", "fake-password", "fake-token-aaaa", "fake-query-token")

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun secretAddon(): Addon {
        val url =
            AddonUrl.parse(
                server.url("/stremio/fake-uuid-1234/ZmFrZS1jb25maWc/manifest.json?x=fake-query-token").toString()
            )
        return Addon(checkNotNull(url), manifestFrom("aiostreams-manifest.json"), isAiostreams = true)
    }

    private fun assertNoSecret(text: String) {
        secrets.forEach { assertFalse("'$it' leaked into: $text", text.contains(it)) }
    }

    @Test
    fun `no log line mentions the configuration path, query or credentials`() = runBlocking {
        val addon = secretAddon()
        server.enqueue(MockResponse.Builder().body(fixture("aiostreams-streams.json")).build())
        server.enqueue(MockResponse.Builder().code(500).build())
        server.enqueue(MockResponse.Builder().body("not json fake-token-aaaa").build())
        server.enqueue(MockResponse.Builder().body(fixture("aiostreams-search.json")).build())

        client.streams(addon, ContentType.Movie, "tt1160419")
        client.meta(addon, ContentType.Movie, "tt1160419")
        client.manifest(addon.url)
        AiostreamsSearchClient(fetcher)
            .search(
                AiostreamsAccount(server.url("/").toString(), "fake-uuid-1234", "fake-password"),
                ContentType.Movie,
                "tt1",
            )

        assertEquals(4, logger.lines.size)
        logger.lines.forEach(::assertNoSecret)
    }

    @Test
    fun `no failure carries the url or the response text`() = runBlocking {
        val addon = secretAddon()
        server.enqueue(MockResponse.Builder().code(404).build())
        server.enqueue(MockResponse.Builder().body("{ broken fake-token-aaaa").build())

        val failures = listOf(client.streams(addon, ContentType.Movie, "tt1"), client.manifest(addon.url))

        failures.forEach { assertNoSecret((it as Outcome.Failure).error.toString()) }
        assertEquals(DomainError.NotFound, (failures[0] as Outcome.Failure).error)
    }

    @Test
    fun `the add-on, its answers and the account print the host only`() = runBlocking {
        val addon = secretAddon()
        server.enqueue(MockResponse.Builder().body(fixture("aiostreams-streams.json")).build())

        val last = client.streamsFromAddons(listOf(addon), ContentType.Movie, "tt1160419").toList().last()

        assertNoSecret(addon.toString())
        assertNoSecret(addon.url.toString())
        assertNoSecret(last.toString())
        assertNoSecret(AiostreamsAccount("https://aio.example.net", "fake-uuid-1234", "fake-password").toString())
    }
}
