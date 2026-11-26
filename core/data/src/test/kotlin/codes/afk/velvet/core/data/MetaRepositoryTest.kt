package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonTimeouts
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.FakeAddonRepository
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MetaRepositoryTest {
    private val harness = Harness(AddonTimeouts(meta = 400.milliseconds))
    private val addons = FakeAddonRepository()
    private lateinit var repository: DefaultMetaRepository

    @Before
    fun setUp() {
        harness.start()
        repository =
            DefaultMetaRepository(
                addons = addons,
                client = harness.client,
                store = harness.database.metas,
                clock = harness.clock,
                logger = harness.logger,
                defaultDispatcher = Dispatchers.Unconfined,
            )
    }

    @After fun tearDown() = harness.stop()

    private fun addon(name: String, resources: List<ResourceKind> = listOf(ResourceKind.Meta)): Addon =
        harness.addon(name, resources = resources).also { addons.install(it) }

    private fun metaJson(name: String, freshness: String = "") =
        """{"meta":{"id":"tt1","type":"movie","name":"$name"}$freshness}"""

    private fun answer(addon: String, name: String, freshness: String = "") =
        harness.route("/$addon/meta/movie/tt1.json", metaJson(name, freshness))

    /** What [metaJson] parses to, so an unchanged answer is equal to the cached one. */
    private fun parsedDetail(name: String) =
        MetaDetail(
            "tt1",
            ContentType.Movie,
            name,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
        )

    private suspend fun cache(
        addon: Addon,
        name: String,
        age: Duration = Duration.ZERO,
        freshness: CacheFreshness = CacheFreshness.Unspecified,
    ) {
        val fetchedAt = harness.clock.instant().minusSeconds(age.inWholeSeconds)
        harness.database.metas.put(
            addon.key,
            ContentType.Movie,
            "tt1",
            Cached(parsedDetail(name), fetchedAt, freshness),
        )
    }

    @Test
    fun `a fresh cache is shown on its own`() = runBlocking {
        val a = addon("a")
        cache(a, "Cached", age = 1.minutes)

        assertEquals(listOf("Cached"), collect())
        assertEquals(0, harness.requestsTo("/a/meta"))
    }

    private suspend fun collect(): List<String> =
        repository.meta(ContentType.Movie, "tt1").let { flow ->
            val seen = mutableListOf<String>()
            flow.collect { outcome ->
                seen += (outcome as? Outcome.Success)?.value?.name ?: "failure:${(outcome as Outcome.Failure).error}"
            }
            seen
        }

    @Test
    fun `without a cache the first add-on that answers wins and the answer is cached`() = runBlocking {
        addon("a")
        answer("a", "From A")

        assertEquals(listOf("From A"), collect())

        harness.route("/a/meta/movie/tt1.json", "{}", code = 500)
        assertEquals(listOf("From A"), collect())
        assertEquals(1, harness.requestsTo("/a/meta"))
    }

    @Test
    fun `add-ons are asked in the user's order and the first that has it wins`() = runBlocking {
        addon("a")
        addon("b")
        addon("c")
        harness.route("/a/meta/movie/tt1.json", """{"meta":null}""")
        answer("b", "From B")
        answer("c", "From C")

        assertEquals(listOf("From B"), collect())
        assertEquals(listOf("/a/meta/movie/tt1.json", "/b/meta/movie/tt1.json"), harness.requested)
    }

    @Test
    fun `an add-on that fails is skipped for the next one`() = runBlocking {
        addon("a")
        addon("b")
        harness.route("/a/meta/movie/tt1.json", "{}", code = 500)
        answer("b", "From B")

        assertEquals(listOf("From B"), collect())
    }

    @Test
    fun `add-ons that do not serve meta for this title are not asked`() = runBlocking {
        addon("streams-only", resources = listOf(ResourceKind.Stream))
        addon("b")
        answer("b", "From B")

        assertEquals(listOf("From B"), collect())
        assertEquals(0, harness.requestsTo("/streams-only"))
    }

    @Test
    fun `with nobody to ask the title is not found`() = runBlocking {
        assertEquals(listOf("failure:${DomainError.NotFound}"), collect())
    }

    @Test
    fun `when every add-on fails the most useful error is reported`() = runBlocking {
        addon("a")
        addon("b")
        harness.stall("/a/meta/movie/tt1.json")

        assertEquals(listOf("failure:${DomainError.Timeout}"), collect())
    }

    @Test
    fun `a stale cache is shown first, then the refreshed answer when it differs`() = runBlocking {
        val a = addon("a")
        cache(a, "Old", age = 7.hours)
        answer("a", "New")

        assertEquals(listOf("Old", "New"), collect())
        assertEquals(listOf("New"), collect())
    }

    @Test
    fun `an unchanged refresh does not emit twice`() = runBlocking {
        val a = addon("a")
        cache(a, "Same", age = 7.hours)
        answer("a", "Same")

        assertEquals(listOf("Same"), collect())
        assertEquals(1, harness.requestsTo("/a/meta"))
    }

    @Test
    fun `a stale cache stays when the refresh fails`() = runBlocking {
        val a = addon("a")
        cache(a, "Old", age = 7.hours)
        harness.route("/a/meta/movie/tt1.json", "{}", code = 503)

        assertEquals(listOf("Old"), collect())
    }

    @Test
    fun `the freshness the add-on sent decides`() = runBlocking {
        val a = addon("a")
        cache(a, "Cached", age = 5.minutes, freshness = CacheFreshness(10.minutes, null, null))
        answer("a", "New")

        assertEquals(listOf("Cached"), collect())
        assertEquals(0, harness.requestsTo("/a/meta"))

        harness.clock.advanceBy(6.minutes)
        assertEquals(listOf("Cached", "New"), collect())
    }

    @Test
    fun `the freshness the add-on sends with an answer is stored with it`() = runBlocking {
        addon("a")
        answer("a", "From A", freshness = freshnessJson(maxAge = 600))

        collect()
        harness.route("/a/meta/movie/tt1.json", "{}", code = 500)
        harness.clock.advanceBy(5.minutes)

        assertEquals(listOf("From A"), collect())
        assertEquals(1, harness.requestsTo("/a/meta"))
    }

    @Test
    fun `an expired cache is not shown while refreshing, but is when refreshing fails within staleError`() =
        runBlocking {
            val a = addon("a")
            val freshness = CacheFreshness(1.hours, 1.hours, 3.hours)
            cache(a, "Old", age = 3.hours, freshness = freshness)
            answer("a", "New")

            assertEquals(listOf("New"), collect())

            cache(a, "Old", age = 3.hours, freshness = freshness)
            harness.route("/a/meta/movie/tt1.json", "{}", code = 503)
            assertEquals(listOf("Old"), collect())
        }

    @Test
    fun `an expired cache whose refresh says the same still shows the answer, once`() = runBlocking {
        // Home asks `first()` of it: a flow that ends having shown nothing crashed the app on start.
        val a = addon("a")
        cache(a, "Same", age = 3.hours, freshness = CacheFreshness(1.hours, 1.hours, 3.hours))
        answer("a", "Same")

        assertEquals(listOf("Same"), collect())
    }

    @Test
    fun `an expired cache beyond staleError is not shown when refreshing fails`() = runBlocking {
        val a = addon("a")
        cache(a, "Old", age = 10.hours, freshness = CacheFreshness(1.hours, 1.hours, 2.hours))
        harness.route("/a/meta/movie/tt1.json", "{}", code = 503)

        assertEquals(listOf("failure:${DomainError.Http(503)}"), collect())
    }
}
