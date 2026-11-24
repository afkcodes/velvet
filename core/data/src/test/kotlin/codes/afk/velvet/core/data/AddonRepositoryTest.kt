package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.InstalledAddon
import codes.afk.velvet.core.testing.FakeAddonHealthStore
import codes.afk.velvet.core.testing.FakeInstalledAddonsStore
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AddonRepositoryTest {
    private val harness = Harness()
    private val store = FakeInstalledAddonsStore()
    private lateinit var repository: DefaultAddonRepository

    @Before
    fun setUp() {
        harness.start()
        repository =
            DefaultAddonRepository(
                store = store,
                database = harness.database,
                calls = FakeAddonHealthStore(),
                client = harness.client,
                clock = harness.clock,
                logger = harness.logger,
                defaultDispatcher = Dispatchers.Unconfined,
            )
    }

    @After fun tearDown() = harness.stop()

    private fun manifestJson(
        name: String,
        resources: String = """["catalog","stream"]""",
        id: String = "org.example.$name",
    ) =
        """{"id":"$id","name":"$name","version":"1.0.0","types":["movie"],"resources":$resources,""" +
            """"catalogs":[{"type":"movie","id":"top","name":"Popular"}]}"""

    private fun serve(name: String, id: String = "org.example.$name") =
        harness.route("/$name/manifest.json", manifestJson(name, id = id))

    private fun link(name: String) = harness.urlOf(name).reveal() + "/manifest.json"

    private suspend fun installed() = store.addons.first()

    private suspend fun names() = repository.addons.first().map { it.manifest.name }

    private suspend fun install(vararg names: String) {
        names.forEach {
            serve(it)
            assertSuccess(repository.add(link(it)))
        }
    }

    @Test
    fun `adding an add-on fetches its manifest, installs it and lists it`() = runBlocking {
        serve("a")

        val added = repository.add(link("a")).value()

        assertEquals("a", added.manifest.name)
        assertEquals(listOf(InstalledAddon(harness.urlOf("a"), false)), installed())
        assertEquals(listOf("a"), names())
    }

    @Test
    fun `a link that is not a manifest url is rejected without asking anyone`() = runBlocking {
        val outcome = repository.add("https://example.net/watch/this")

        assertEquals(DomainError.NotAnAddon, outcome.error())
        assertEquals(emptyList<String>(), harness.requested)
        assertEquals(emptyList<InstalledAddon>(), installed())
    }

    @Test
    fun `a page that is not a manifest is rejected`() = runBlocking {
        harness.route("/a/manifest.json", "<html>Not an add-on</html>")

        assertEquals(DomainError.NotAnAddon, repository.add(link("a")).error())
        assertEquals(emptyList<InstalledAddon>(), installed())
    }

    @Test
    fun `json that is not a manifest is rejected`() = runBlocking {
        harness.route("/a/manifest.json", """{"error":"nothing here"}""")

        assertEquals(DomainError.NotAnAddon, repository.add(link("a")).error())
    }

    @Test
    fun `a manifest that offers nothing Velvet can use is rejected`() = runBlocking {
        harness.route("/a/manifest.json", manifestJson("a", resources = """["addon_catalog"]"""))

        assertEquals(DomainError.NotAnAddon, repository.add(link("a")).error())
        assertEquals(emptyList<InstalledAddon>(), installed())
    }

    @Test
    fun `an add-on that can't be reached is not installed and says why`() = runBlocking {
        assertEquals(DomainError.NotFound, repository.add(link("missing")).error())
        harness.route("/down/manifest.json", "{}", code = 503)

        assertEquals(DomainError.Http(503), repository.add(link("down")).error())
        assertEquals(emptyList<InstalledAddon>(), installed())
    }

    @Test
    fun `adding an installed add-on again keeps one copy in place`() = runBlocking {
        install("a", "b")

        assertSuccess(repository.add(link("a")))

        assertEquals(listOf("a", "b"), names())
        assertEquals(2, installed().size)
    }

    @Test
    fun `adding as aiostreams marks it and clears the earlier mark`() = runBlocking {
        serve("a")
        serve("b")

        assertSuccess(repository.add(link("a"), isAiostreams = true))
        assertSuccess(repository.add(link("b"), isAiostreams = true))

        assertEquals(listOf(false, true), installed().map { it.isAiostreams })
        assertEquals(listOf("b"), repository.addons.first().filter { it.isAiostreams }.map { it.manifest.name })
    }

    @Test
    fun `with no choice made the manifest decides, not the order the add-ons come in`() = runBlocking {
        serve("torrentio", id = "com.stremio.torrentio.addon")
        serve("aio", id = "com.aiostreams.viren070.0a1b2c3d4e5f")

        assertSuccess(repository.add(link("torrentio")))
        assertEquals(listOf(false), installed().map { it.isAiostreams })

        assertSuccess(repository.add(link("aio")))
        assertEquals(listOf(false, true), installed().map { it.isAiostreams })
    }

    @Test
    fun `a second add-on that looks like AIOStreams does not take the mark`() = runBlocking {
        serve("one", id = "com.aiostreams.viren070.aaaaaaaaaaaa")
        serve("two", id = "com.aiostreams.viren070.bbbbbbbbbbbb")

        assertSuccess(repository.add(link("one")))
        assertSuccess(repository.add(link("two")))

        assertEquals(listOf(true, false), installed().map { it.isAiostreams })
    }

    @Test
    fun `an explicit no keeps an AIOStreams manifest unmarked, and an explicit yes marks any add-on`() = runBlocking {
        serve("aio", id = "aiostreams.viren070.com.0a1b2c3d4e5f")
        serve("other")

        assertSuccess(repository.add(link("aio"), isAiostreams = false))
        assertEquals(listOf(false), installed().map { it.isAiostreams })

        assertSuccess(repository.add(link("other"), isAiostreams = true))
        assertEquals(listOf(false, true), installed().map { it.isAiostreams })
    }

    @Test
    fun `marking aiostreams moves the mark and can clear it`() = runBlocking {
        install("a", "b")

        assertSuccess(repository.markAiostreams(harness.urlOf("b")))
        assertEquals(listOf(false, true), installed().map { it.isAiostreams })

        assertSuccess(repository.markAiostreams(harness.urlOf("a")))
        assertEquals(listOf(true, false), installed().map { it.isAiostreams })

        assertSuccess(repository.markAiostreams(null))
        assertEquals(listOf(false, false), installed().map { it.isAiostreams })
    }

    @Test
    fun `reordering moves an add-on and keeps the others in order`() = runBlocking {
        install("a", "b", "c")

        assertSuccess(repository.reorder(harness.urlOf("c"), 0))
        assertEquals(listOf("c", "a", "b"), names())

        assertSuccess(repository.reorder(harness.urlOf("c"), 1))
        assertEquals(listOf("a", "c", "b"), names())

        assertSuccess(repository.reorder(harness.urlOf("a"), 99))
        assertEquals(listOf("c", "b", "a"), names())
    }

    @Test
    fun `reordering an add-on that is not installed changes nothing`() = runBlocking {
        install("a", "b")

        assertSuccess(repository.reorder(harness.urlOf("zzz"), 0))

        assertEquals(listOf("a", "b"), names())
    }

    @Test
    fun `removing an add-on uninstalls it and forgets its cache`() = runBlocking {
        install("a", "b")

        assertSuccess(repository.remove(harness.urlOf("a")))

        assertEquals(listOf("b"), names())
        assertEquals(listOf(harness.urlOf("b")), installed().map { it.url })
        assertEquals(setOf(AddonKey.of(harness.urlOf("b"))), harness.database.manifests.observeAll().first().keys)
    }

    @Test
    fun `removing an add-on that is not installed succeeds`() = runBlocking {
        assertSuccess(repository.remove(harness.urlOf("nobody")))
    }

    @Test
    fun `an installed add-on whose manifest is not cached is left out of the list`() = runBlocking {
        store.update { listOf(InstalledAddon(harness.urlOf("a"), false)) }

        assertEquals(emptyList<String>(), names())
    }

    @Test
    fun `refreshing fetches a manifest that is not cached and updates the others`() = runBlocking {
        install("a")
        store.update { it + InstalledAddon(harness.urlOf("b"), false) }
        serve("b")
        harness.route("/a/manifest.json", manifestJson("a").replace("\"1.0.0\"", "\"2.0.0\""))
        harness.clock.advanceBy(2.minutes * 60)

        assertSuccess(repository.refreshManifests())

        assertEquals(listOf("2.0.0", "1.0.0"), repository.addons.first().map { it.manifest.version })
    }

    @Test
    fun `refreshing leaves manifests fetched within the hour alone unless forced`() = runBlocking {
        install("a")
        val before = harness.requestsTo("/a/manifest.json")
        harness.clock.advanceBy(30.minutes)

        assertSuccess(repository.refreshManifests())
        assertEquals(before, harness.requestsTo("/a/manifest.json"))

        assertSuccess(repository.refreshManifests(force = true))
        assertEquals(before + 1, harness.requestsTo("/a/manifest.json"))
    }

    @Test
    fun `an add-on that does not answer keeps its cached manifest while the others refresh`() = runBlocking {
        install("a", "b")
        harness.route("/a/manifest.json", "{}", code = 500)
        harness.route("/b/manifest.json", manifestJson("b").replace("\"1.0.0\"", "\"3.0.0\""))

        assertSuccess(repository.refreshManifests(force = true))

        assertEquals(listOf("1.0.0", "3.0.0"), repository.addons.first().map { it.manifest.version })
    }

    @Test
    fun `refreshing fails only when every add-on asked failed`() = runBlocking {
        install("a", "b")
        harness.route("/a/manifest.json", "{}", code = 500)
        harness.route("/b/manifest.json", "{}", code = 500)

        assertEquals(DomainError.Http(500), repository.refreshManifests(force = true).error())
        assertEquals(listOf("a", "b"), names())
    }

    @Test
    fun `refreshing with nothing installed succeeds`() = runBlocking {
        assertSuccess(repository.refreshManifests(force = true))
    }

    @Test
    fun `a failing store is reported as a storage error`() = runBlocking {
        serve("a")
        store.failWith = IOException("disk full")

        assertEquals(DomainError.Storage, repository.add(link("a")).error())
        assertEquals(DomainError.Storage, repository.remove(harness.urlOf("a")).error())
        assertEquals(DomainError.Storage, repository.reorder(harness.urlOf("a"), 0).error())
        assertEquals(DomainError.Storage, repository.markAiostreams(null).error())
    }

    @Test
    fun `nothing the repository logs contains an add-on url`() = runBlocking {
        install("a")
        harness.route("/a/manifest.json", "{}", code = 500)
        repository.refreshManifests(force = true)

        val log = harness.logger.lines.joinToString("\n")
        assertTrue(harness.logger.lines.isNotEmpty())
        assertFalse(log.contains("/a/"))
        assertFalse(log.contains(harness.urlOf("a").reveal()))
    }
}
