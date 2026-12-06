package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.network.HttpFetcher
import codes.afk.velvet.core.network.createHttpClient
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Real HTTP against MockWebServer, so these run in real time; the fan-out's timing is tested in virtual time. */
class AddonClientTest {
    private val server = MockWebServer()
    private val prefix = "/stremio/fake-uuid/ZmFrZQ"
    private val fetcher = HttpFetcher(createHttpClient("test", RecordingLogger()), Dispatchers.IO)
    private val client = AddonClient(fetcher)

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun url(path: String = prefix): AddonUrl =
        checkNotNull(AddonUrl.parse(server.url("$path/manifest.json").toString()))

    private fun addon(isAiostreams: Boolean = false, path: String = prefix): Addon =
        Addon(url(path), manifestFrom("aiostreams-manifest.json"), isAiostreams)

    private fun respond(body: String, code: Int = 200) {
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
    }

    private fun <T> Outcome<T>.value(): T = (this as Outcome.Success).value

    private fun <T> Outcome<T>.error(): DomainError = (this as Outcome.Failure).error

    private class Observed(val key: AddonKey, val answered: Boolean, val elapsedMillis: Long)

    private fun observing(into: MutableList<Observed>) =
        AddonClient(
            fetcher,
            observer = { key, answered, elapsed -> into += Observed(key, answered, elapsed.inWholeMilliseconds) },
        )

    @Test
    fun `every call to an add-on is reported by key with whether it answered`() = runBlocking {
        val seen = mutableListOf<Observed>()
        val observed = observing(seen)
        respond(fixture("cinemeta-manifest.json"))
        respond("""{"metas":[]}""")
        respond("{}", code = 500)

        observed.manifest(url())
        observed.catalog(addon(), ContentType.Movie, "top")
        observed.catalog(addon(), ContentType.Movie, "top")

        assertEquals(listOf(true, true, false), seen.map { it.answered })
        assertEquals(setOf(AddonKey.of(url())), seen.map { it.key }.toSet())
    }

    @Test
    fun `an add-on that says it has nothing for the request still answered`() = runBlocking {
        val seen = mutableListOf<Observed>()
        respond("{}", code = 404)

        observing(seen).meta(addon(), ContentType.Movie, "tt1")

        assertEquals(listOf(true), seen.map { it.answered })
    }

    @Test
    fun `a request that timed out is reported as no answer`() = runBlocking {
        val seen = mutableListOf<Observed>()
        server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())
        val slow =
            AddonClient(
                fetcher,
                AddonTimeouts(catalog = 200.milliseconds),
                observer = { key, answered, elapsed ->
                    seen += Observed(key, answered, elapsed.inWholeMilliseconds)
                },
            )

        slow.catalog(addon(), ContentType.Movie, "top")

        assertEquals(listOf(false), seen.map { it.answered })
        assertTrue(seen.single().elapsedMillis >= 150)
    }

    @Test
    fun `the stream fan-out reports each add-on it asked`() = runBlocking {
        val seen = mutableListOf<Observed>()
        respond("""{"streams":[]}""")

        observing(seen).streamsFromAddons(listOf(addon()), ContentType.Movie, "tt1").last()

        assertEquals(listOf(true), seen.map { it.answered })
    }

    @Test
    fun `fetches and parses a manifest`() = runBlocking {
        respond(fixture("cinemeta-manifest.json"))

        val manifest = client.manifest(url()).value()

        assertEquals("Cinemeta", manifest.name)
        assertEquals("$prefix/manifest.json", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `fetches a catalog page with search and skip extras`() = runBlocking {
        respond(fixture("cinemeta-catalog-search-dune.json"))

        val page =
            client.catalog(addon(), ContentType.Movie, "top", linkedMapOf("search" to "dune", "skip" to "20")).value()

        assertEquals(listOf("tt1160419", "tt15239678", "tt0087182"), page.value.map { it.id })
        assertEquals("$prefix/catalog/movie/top/search=dune&skip=20.json", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `a catalog page carries the freshness the add-on sent`() = runBlocking {
        respond(fixture("cinemeta-catalog-search-dune.json"))

        val page = client.catalog(addon(), ContentType.Movie, "top").value()

        assertEquals(
            CacheFreshness(maxAge = 86_400.seconds, staleRevalidate = 3_600.seconds, staleError = 604_800.seconds),
            page.freshness,
        )
    }

    @Test
    fun `a catalog page without freshness fields is unspecified`() = runBlocking {
        respond("""{"metas":[]}""")

        assertEquals(CacheFreshness.Unspecified, client.catalog(addon(), ContentType.Movie, "top").value().freshness)
    }

    @Test
    fun `a negative freshness is treated as zero`() = runBlocking {
        respond("""{"metas":[],"cacheMaxAge":-5}""")

        assertEquals(0.seconds, client.catalog(addon(), ContentType.Movie, "top").value().freshness.maxAge)
    }

    @Test
    fun `fetches the meta of a series with its episodes`() = runBlocking {
        respond(fixture("cinemeta-meta-series-tt0903747.json"))

        val meta = checkNotNull(client.meta(addon(), ContentType.Series, "tt0903747").value().value.detail())

        assertEquals("Breaking Bad", meta.name)
        assertEquals(5, meta.videos.size)
        assertEquals("$prefix/meta/series/tt0903747.json", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `a meta carries the freshness the add-on sent`() = runBlocking {
        respond("""{"meta":{"id":"tt1","type":"movie","name":"One"},"cacheMaxAge":600,"staleRevalidate":60}""")

        val meta = client.meta(addon(), ContentType.Movie, "tt1").value()

        assertEquals(
            CacheFreshness(maxAge = 600.seconds, staleRevalidate = 60.seconds, staleError = null),
            meta.freshness,
        )
    }

    @Test
    fun `an answer without a meta is not found`() = runBlocking {
        respond("""{"meta":null}""")

        assertEquals(DomainError.NotFound, client.meta(addon(), ContentType.Movie, "tt1").error())
    }

    @Test
    fun `fetches streams for an episode id`() = runBlocking {
        respond(fixture("aiostreams-streams.json"))

        val streams = client.streams(addon(isAiostreams = true), ContentType.Series, "tt0903747:1:1").value()

        assertEquals(4, streams.size)
        assertEquals("$prefix/stream/series/tt0903747:1:1.json", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `hides raw torrents from add-ons other than AIOStreams, and unplayable youtube links everywhere`() =
        runBlocking {
            respond(fixture("torrentio-streams.json"))
            respond(fixture("aiostreams-streams.json"))

            val fromTorrentio = client.streams(addon(isAiostreams = false), ContentType.Movie, "tt1160419").value()
            val fromAiostreams = client.streams(addon(isAiostreams = true), ContentType.Movie, "tt1160419").value()

            assertEquals(1, fromTorrentio.size)
            assertTrue(fromTorrentio.single().source is StreamSource.Url)
            assertEquals(
                listOf("Url", "Url", "Torrent", "External"),
                fromAiostreams.map { it.source::class.simpleName },
            )
        }

    @Test
    fun `fetches subtitles with the file details as extras`() = runBlocking {
        respond(fixture("subtitles.json"))

        val subtitles =
            client
                .subtitles(addon(), ContentType.Movie, "tt1160419", linkedMapOf("videoHash" to "8465d5a8c8b3d6d0"))
                .value()

        assertEquals(listOf("eng", "spa", "und"), subtitles.map { it.language })
        assertEquals(
            "$prefix/subtitles/movie/tt1160419/videoHash=8465d5a8c8b3d6d0.json",
            server.takeRequest().url.encodedPath,
        )
    }

    private suspend fun everyCall(): List<Outcome<*>> =
        listOf(
            client.manifest(url()),
            client.catalog(addon(), ContentType.Movie, "top"),
            client.meta(addon(), ContentType.Movie, "tt1"),
            client.streams(addon(), ContentType.Movie, "tt1"),
            client.subtitles(addon(), ContentType.Movie, "tt1"),
        )

    @Test
    fun `http statuses become domain errors on every call`() = runBlocking {
        listOf(404 to DomainError.NotFound, 401 to DomainError.Unauthorized, 503 to DomainError.Http(503)).forEach {
            (status, expected) ->
            repeat(5) { respond("{}", status) }

            assertEquals("status $status", List(5) { Outcome.Failure(expected) }, everyCall())
        }
    }

    @Test
    fun `malformed json becomes a parse error on every call`() = runBlocking {
        repeat(5) { respond("""<html>not json fake-secret</html>""") }

        everyCall().forEach { assertTrue(it is Outcome.Failure && it.error is DomainError.Parse) }
    }

    @Test
    fun `an unreachable add-on is a network error`() = runBlocking {
        val addon = addon()
        server.close()

        assertEquals(DomainError.Network, client.streams(addon, ContentType.Movie, "tt1").error())
    }

    @Test
    fun `an add-on that never answers times out`() = runBlocking {
        val impatient = AddonClient(fetcher, AddonTimeouts(streams = 150.milliseconds))
        server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())

        assertEquals(DomainError.Timeout, impatient.streams(addon(), ContentType.Movie, "tt1").error())
    }

    @Test
    fun `asks only the add-ons that serve the request and keeps AIOStreams first`() = runBlocking {
        val torrentioManifest = manifestFrom("mixed-resources-manifest.json")
        val cinemetaManifest = manifestFrom("cinemeta-manifest.json")
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse =
                    when (request.url.encodedPath) {
                        "/torrentio/stream/movie/tt1160419.json" ->
                            MockResponse.Builder().body(fixture("torrentio-streams.json")).build()
                        "/aio/stream/movie/tt1160419.json" ->
                            MockResponse.Builder().body(fixture("aiostreams-streams.json")).build()
                        else -> MockResponse.Builder().code(500).build()
                    }
            }
        val addons =
            listOf(
                Addon(url("/cinemeta"), cinemetaManifest),
                Addon(url("/torrentio"), torrentioManifest),
                Addon(url("/aio"), manifestFrom("aiostreams-manifest.json"), isAiostreams = true),
            )

        val last = client.streamsFromAddons(addons, ContentType.Movie, "tt1160419").toList().last()

        assertEquals(
            listOf("/aio", "/torrentio"),
            last.answered.map { it.addon.url.reveal().substringAfter(server.port.toString()) },
        )
        assertEquals(listOf(4, 1), last.answered.map { (it.outcome as Outcome.Success).value.size })
        assertTrue(last.isComplete)
        assertEquals(2, server.requestCount)
    }
}
