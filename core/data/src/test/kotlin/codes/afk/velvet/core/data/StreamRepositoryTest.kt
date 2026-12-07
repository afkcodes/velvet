package codes.afk.velvet.core.data

import app.cash.turbine.test
import codes.afk.velvet.core.addons.AddonTimeouts
import codes.afk.velvet.core.addons.AiostreamsSearchClient
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AiostreamsAccount
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.network.HttpFetcher
import codes.afk.velvet.core.network.createHttpClient
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.FakeAiostreamsAccountStore
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StreamRepositoryTest {
    private val timeouts = AddonTimeouts(streams = 500.milliseconds, search = 500.milliseconds)
    private val harness = Harness(timeouts)
    private val addons = FakeAddonRepository()
    private val accounts = FakeAiostreamsAccountStore()
    private var country = "US"

    @Before
    fun setUp() {
        harness.start()
    }

    @After fun tearDown() = harness.stop()

    private fun repository() =
        DefaultStreamRepository(
            addons = addons,
            accounts = accounts,
            client = harness.client,
            search =
                AiostreamsSearchClient(HttpFetcher(createHttpClient("test", harness.logger), Dispatchers.IO), timeouts),
            countryFilter = CountryFilter(country),
            defaultDispatcher = Dispatchers.Default,
        )

    private fun addon(name: String, isAiostreams: Boolean = false): Addon =
        harness.addon(name, isAiostreams = isAiostreams).also { addons.install(it) }

    private fun streamsJson(vararg streams: Pair<String, List<String>>) =
        """{"streams":[${streams.joinToString(",") { (name, countries) ->
            """{"name":"$name","url":"https://cdn.example.net/$name.mkv","behaviorHints":{"countryWhitelist":[${countries.joinToString(",") { "\"$it\"" }}]}}"""
        }}]}"""

    private fun serve(addon: String, vararg streams: Pair<String, List<String>>) =
        harness.route("/$addon/stream/movie/tt1.json", streamsJson(*streams))

    private fun account() = AiostreamsAccount(harness.serverRoot(), "fake-uuid", "fake-password")

    private fun StreamResults.names(): List<List<String?>> =
        sources.answered.map { response ->
            (response.outcome as Outcome.Success).value.map { it.name }
        }

    private suspend fun last(): StreamResults {
        var last: StreamResults? = null
        repository().streams(ContentType.Movie, "tt1").collect { last = it }
        return checkNotNull(last)
    }

    @Test
    fun `streams from every add-on that serves the video, AIOStreams first`() = runBlocking {
        addon("a")
        addon("aio", isAiostreams = true)
        serve("a", "A1" to emptyList())
        serve("aio", "X1" to emptyList(), "X2" to emptyList())

        val result = last()

        assertEquals(listOf(listOf("X1", "X2"), listOf("A1")), result.names())
        assertTrue(result.sources.isComplete)
    }

    @Test
    fun `a snapshot is emitted as each add-on answers`() = runBlocking {
        addon("a")
        addon("b")
        serve("a", "A1" to emptyList())
        harness.stall("/b/stream/movie/tt1.json")

        repository().streams(ContentType.Movie, "tt1").test {
            val first = awaitItem()
            assertEquals(listOf(listOf("A1")), first.names())
            assertEquals(1, first.sources.pending.size)

            val done = awaitItem()
            assertTrue(done.sources.isComplete)
            assertEquals(DomainError.Timeout, (done.sources.answered.last().outcome as Outcome.Failure).error)
            awaitComplete()
        }
    }

    @Test
    fun `the snapshots of one request share their streams and their reader, so each stream is read once`() =
        runBlocking {
            addon("a")
            addon("b")
            serve("a", "A1" to emptyList(), "A2" to listOf("us"))
            harness.stall("/b/stream/movie/tt1.json")

            repository().streams(ContentType.Movie, "tt1").test {
                val first = awaitItem()
                val done = awaitItem()
                awaitComplete()

                assertSame(first.reader, done.reader)
                val arrived = (first.sources.answered.single().outcome as Outcome.Success).value
                val kept = (done.sources.answered.first().outcome as Outcome.Success).value
                arrived.zip(kept).forEach { (stream, again) -> assertSame(stream, again) }
            }
        }

    @Test
    fun `streams restricted to other countries are left out`() = runBlocking {
        addon("a")
        serve(
            "a",
            "open" to emptyList(),
            "us-only" to listOf("us"),
            "uk-only" to listOf("gb"),
            "both" to listOf("gb", "US"),
        )

        assertEquals(listOf(listOf("open", "us-only", "both")), last().names())
    }

    @Test
    fun `the whitelist may use three-letter codes`() = runBlocking {
        addon("a")
        serve("a", "usa" to listOf("usa"), "gbr" to listOf("gbr"))

        assertEquals(listOf(listOf("usa")), last().names())
    }

    @Test
    fun `an unknown device country sees only streams with no restriction`() = runBlocking {
        country = ""
        addon("a")
        serve("a", "open" to emptyList(), "us-only" to listOf("us"))

        assertEquals(listOf(listOf("open")), last().names())
    }

    @Test
    fun `external and playable links are kept and the source is untouched`() = runBlocking {
        addon("a")
        serve("a", "S" to emptyList())

        val stream = (last().sources.answered.single().outcome as Outcome.Success).value.single()

        assertEquals(StreamSource.Url("https://cdn.example.net/S.mkv"), stream.source)
    }

    @Test
    fun `without an account the search api is not asked`() = runBlocking {
        addon("a")
        serve("a", "A1" to emptyList())

        val result = last()

        assertEquals(SearchDetails.NotConfigured, result.details)
        assertEquals(0, harness.requestsTo("/api/v1/search"))
    }

    @Test
    fun `with an account the search api details join the streams`() = runBlocking {
        accounts.set(account())
        addon("aio", isAiostreams = true)
        serve("aio", "X1" to emptyList())
        harness.route(
            "/api/v1/search?type=movie&id=tt1",
            """{"success":true,"data":{"results":[{"filename":"A.mkv","parsedFile":{"resolution":"2160p"}}]}}""",
        )

        val result = last()

        val details = result.details as SearchDetails.Loaded
        assertEquals(listOf("A.mkv"), details.results.map { it.filename })
        assertEquals(listOf(listOf("X1")), result.names())
    }

    @Test
    fun `details that arrive before the streams wait for them`() = runBlocking {
        accounts.set(account())
        addon("aio", isAiostreams = true)
        harness.route("/aio/stream/movie/tt1.json", streamsJson("X1" to emptyList()), delayMillis = 200)
        harness.route("/api/v1/search?type=movie&id=tt1", """{"success":true,"data":{"results":[]}}""")

        repository().streams(ContentType.Movie, "tt1").test {
            val first = awaitItem()
            assertTrue("streams are in before anything is shown", first.sources.answered.isNotEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failing search api leaves the streams standing`() = runBlocking {
        accounts.set(account())
        addon("aio", isAiostreams = true)
        serve("aio", "X1" to emptyList())
        harness.route("/api/v1/search?type=movie&id=tt1", "{}", code = 401)

        val result = last()

        assertEquals(SearchDetails.Failed(DomainError.Unauthorized), result.details)
        assertEquals(listOf(listOf("X1")), result.names())
    }

    @Test
    fun `with no add-on to ask the result is complete and empty`() = runBlocking {
        val result = last()

        assertEquals(emptyList<List<String?>>(), result.names())
        assertTrue(result.sources.isComplete)
    }
}
