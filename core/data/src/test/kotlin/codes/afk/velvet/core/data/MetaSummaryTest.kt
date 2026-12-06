package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonTimeouts
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.FakeAddonRepository
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * What a card or a hero reads of a title: without its episodes, from memory for the whole app, else the cache, else the
 * add-ons, counted as requests to the add-on's server. The title's page still reads it whole, from the same cache.
 */
@RunWith(RobolectricTestRunner::class)
class MetaSummaryTest {
    private val harness = Harness(AddonTimeouts(meta = 2_000.milliseconds))
    private val addons = FakeAddonRepository()
    private lateinit var repository: DefaultMetaRepository
    private lateinit var cinemeta: Addon

    @Before
    fun setUp() {
        harness.start()
        cinemeta = harness.addon("a", resources = listOf(ResourceKind.Meta)).also { addons.install(it) }
        repository = newRepository()
    }

    /** A repository with nothing in memory, as after the app starts again. */
    private fun newRepository() =
        DefaultMetaRepository(
            addons = addons,
            client = harness.client,
            store = harness.database.metas,
            clock = harness.clock,
            logger = harness.logger,
            defaultDispatcher = Dispatchers.Unconfined,
        )

    @After fun tearDown() = harness.stop()

    private fun series(name: String = "Show", episodes: String = EPISODES) =
        """{"id":"tt1","type":"series","name":"$name","logo":"https://img.example.net/logo.png","videos":[$episodes]}"""

    private fun answer(body: String = series(), freshness: String = "", delayMillis: Long = 0) =
        harness.route("/a/meta/series/tt1.json", """{"meta":$body$freshness}""", delayMillis = delayMillis)

    private fun requests() = harness.requestsTo("/a/meta")

    private suspend fun cache(body: String = series(), age: Duration = Duration.ZERO) {
        val fetchedAt = harness.clock.instant().minusSeconds(age.inWholeSeconds)
        harness.database.metas.put(
            cinemeta.key,
            ContentType.Series,
            "tt1",
            Cached(body, fetchedAt, CacheFreshness.Unspecified),
        )
    }

    private suspend fun summary(videoId: String? = null) = repository.summary(ContentType.Series, "tt1", videoId)

    @Test
    fun `a title is asked about once, then remembered for the whole app`() = runBlocking {
        answer()

        val first = checkNotNull(summary())
        repeat(5) { summary() }

        assertEquals("Show", first.name)
        assertEquals(2, first.seasonCount)
        assertEquals(1, requests())
    }

    @Test
    fun `a fresh or stale cache answers without asking anyone`() = runBlocking {
        cache(age = 20.hours)

        assertEquals("Show", summary()?.name)
        assertEquals(0, requests())
    }

    @Test
    fun `an expired cache is asked again, and shown only if the add-ons fail`() = runBlocking {
        cache(series("Old"), age = 40.hours)
        answer(series("New"))
        assertEquals("New", summary()?.name)

        repository = newRepository()
        cache(series("Old"), age = 40.hours)
        harness.route("/a/meta/series/tt1.json", "{}", code = 503)
        assertEquals("Old", summary()?.name)
    }

    @Test
    fun `cards and heroes asking about one title at once make one request`() = runBlocking {
        answer(delayMillis = 200)

        val names = coroutineScope { List(4) { async { summary()?.name } }.awaitAll() }

        assertEquals(List(4) { "Show" }, names)
        assertEquals(1, requests())
    }

    @Test
    fun `a request nobody waits for any more is given up and not remembered`() = runBlocking {
        answer(delayMillis = 1_000)

        assertNull(withTimeoutOrNull(100) { summary() })
        // Its answer would have been remembered; given up, the next ask asks again.
        answer()
        assertEquals("Show", summary()?.name)
        assertEquals(2, requests())
    }

    @Test
    fun `a title nobody has is not asked about again for a while`() = runBlocking {
        harness.route("/a/meta/series/tt1.json", """{"meta":null}""")

        assertNull(summary())
        assertNull(summary())
        assertEquals(1, requests())

        harness.clock.advanceBy(2.minutes)
        assertNull(summary())
        assertEquals(2, requests())
    }

    @Test
    fun `the episode being watched comes with the title, read from the same answer`() = runBlocking {
        answer()

        assertEquals("https://img.example.net/s2e1.jpg", summary("tt1:2:1")?.video?.thumbnail)
        // The title without the episode is read from what that request cached.
        assertEquals("Show", summary()?.name)
        assertEquals(1, requests())
    }

    @Test
    fun `a card never reads the episodes, so an answer the title page can't read still gives a summary`() =
        runBlocking {
            // The first episode lacks its id: reading the whole detail fails on it; a card never looks.
            answer(series(episodes = """{"season":1,"episode":1},$EPISODES"""))

            assertEquals("Show", summary()?.name)
            val page = repository.meta(ContentType.Series, "tt1").first()
            assertTrue((page as Outcome.Failure).error is DomainError.Parse)
        }

    @Test
    fun `the title page reads whole what a card fetched, without asking again`() = runBlocking {
        answer()
        summary()

        val page = (repository.meta(ContentType.Series, "tt1").first() as Outcome.Success).value

        assertEquals(listOf("tt1:1:1", "tt1:2:1"), page.videos.map { it.id })
        assertEquals(1, requests())
    }

    @Test
    fun `a title page's refresh is what cards read next`() = runBlocking {
        cache(series("Old"), age = 7.hours)
        assertEquals("Old", summary()?.name)
        answer(series("New"))

        repository.meta(ContentType.Series, "tt1").collect {}

        assertEquals("New", summary()?.name)
    }

    @Test
    fun `what is known without asking never asks`() = runBlocking {
        answer()

        assertNull(repository.knownSummary(ContentType.Series, "tt1"))
        cache()
        assertEquals("Show", repository.knownSummary(ContentType.Series, "tt1")?.name)
        assertEquals(0, requests())
    }

    private companion object {
        const val EPISODES =
            """{"id":"tt1:1:1","season":1,"episode":1,"thumbnail":"https://img.example.net/s1e1.jpg"},""" +
                """{"id":"tt1:2:1","season":2,"episode":1,"thumbnail":"https://img.example.net/s2e1.jpg"}"""
    }
}
