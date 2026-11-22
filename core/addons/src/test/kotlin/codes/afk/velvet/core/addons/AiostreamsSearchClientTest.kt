package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.AiostreamsAccount
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.network.HttpFetcher
import codes.afk.velvet.core.network.createHttpClient
import java.util.Base64
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AiostreamsSearchClientTest {
    private val server = MockWebServer()
    private val fetcher = HttpFetcher(createHttpClient("test", RecordingLogger()), Dispatchers.IO)
    private val client = AiostreamsSearchClient(fetcher)

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun account(serverUrl: String = server.url("/").toString().trimEnd('/')) =
        AiostreamsAccount(serverUrl, uuid = "fake-uuid-1234", password = "fake-password")

    private fun respond(body: String, code: Int = 200) {
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
    }

    private fun search(type: ContentType = ContentType.Movie, id: String = "tt1160419") = runBlocking {
        client.search(account(), type, id)
    }

    private fun Outcome<List<SearchResult>>.results() = (this as Outcome.Success).value

    @Test
    fun `reads the structured details of each release`() {
        respond(fixture("aiostreams-search.json"))

        val first = search().results().first()

        assertEquals(
            SearchResult(
                source =
                    StreamSource.Url("https://aio.example.net/api/v1/proxy/fake-token-aaaa/Dune.Part.Two.2160p.mkv"),
                filename = "Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR.TrueHD.Atmos.7.1-GRP.mkv",
                bingeGroup = "aiostreams|torbox|2160p|remux|GRP",
                resolution = "2160p",
                quality = "BluRay REMUX",
                encode = "HEVC",
                visualTags = listOf("DV", "HDR10"),
                audioTags = listOf("TrueHD", "Atmos"),
                releaseGroup = "GRP",
                sizeBytes = 84_183_982_080,
                bitrate = 67_620_000,
                seeders = null,
                service = "torbox",
                cached = true,
                indexer = "ThePirateBay",
            ),
            first,
        )
    }

    @Test
    fun `reads a torrent result with seeders and an unknown cache state`() {
        respond(fixture("aiostreams-search.json"))

        val torrent = search().results()[1]

        assertEquals(
            StreamSource.Torrent(
                "0123456789abcdef0123456789abcdef01234567",
                2,
                listOf("tracker:udp://tracker.example.org:1337/announce"),
            ),
            torrent.source,
        )
        assertEquals(120, torrent.seeders)
        assertEquals(null, torrent.cached)
        assertEquals(listOf("DD+"), torrent.audioTags)
    }

    @Test
    fun `a sparse result has empty tags and no details`() {
        respond(fixture("aiostreams-search.json"))

        val sparse = search().results()[2]

        assertEquals(null, sparse.resolution)
        assertEquals(emptyList<String>(), sparse.visualTags)
        assertEquals(false, sparse.cached)
        assertEquals("torbox", sparse.service)
    }

    @Test
    fun `asks the server's search endpoint with basic auth`() {
        respond(fixture("aiostreams-search.json"))

        search(ContentType.Series, "tt0903747:1:1")

        val request = server.takeRequest()
        assertEquals("/api/v1/search", request.url.encodedPath)
        assertEquals("series", request.url.queryParameter("type"))
        assertEquals("tt0903747:1:1", request.url.queryParameter("id"))
        val expected = "Basic " + Base64.getEncoder().encodeToString("fake-uuid-1234:fake-password".toByteArray())
        assertEquals(expected, request.headers["Authorization"])
    }

    @Test
    fun `a trailing slash on the server address makes no difference`() {
        respond(fixture("aiostreams-search.json"))

        runBlocking { client.search(account(server.url("/").toString()), ContentType.Movie, "tt1") }

        assertEquals("/api/v1/search", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `wrong credentials are unauthorized`() {
        respond("""{"success":false,"error":{"code":"USER_INVALID_DETAILS","message":"Invalid"},"data":null}""", 401)

        assertEquals(Outcome.Failure(DomainError.Unauthorized), search())
    }

    @Test
    fun `a server error is a failure the caller can fall back from`() {
        respond("boom", 500)

        assertEquals(Outcome.Failure(DomainError.Http(500)), search())
    }

    @Test
    fun `a body that is not the search response is a parse error`() {
        respond("<html>proxy error</html>")

        assertTrue((search() as Outcome.Failure).error is DomainError.Parse)
    }

    @Test
    fun `an error reported inside a 200 response is a failure`() {
        respond("""{"success":false,"detail":null,"error":{"code":"BAD_REQUEST","message":"x"},"data":null}""")

        assertTrue((search() as Outcome.Failure).error is DomainError.Parse)
    }

    @Test
    fun `a server that never answers times out`() {
        val impatient = AiostreamsSearchClient(fetcher, AddonTimeouts(search = 150.milliseconds))
        server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())

        val outcome = runBlocking { impatient.search(account(), ContentType.Movie, "tt1") }

        assertEquals(Outcome.Failure(DomainError.Timeout), outcome)
    }

    @Test
    fun `an unreachable server is a network error`() {
        val unreachable = account()
        server.close()

        assertEquals(
            Outcome.Failure(DomainError.Network),
            runBlocking { client.search(unreachable, ContentType.Movie, "tt1") },
        )
    }
}
