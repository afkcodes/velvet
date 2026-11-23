package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.model.AddonCall
import codes.afk.velvet.core.model.AddonHealth
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.InstalledAddon
import codes.afk.velvet.core.testing.FakeAddonHealthStore
import codes.afk.velvet.core.testing.FakeInstalledAddonsStore
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What an add-on's own page needs of the repository: on/off, "Check it now", and how it has been answering. */
@RunWith(RobolectricTestRunner::class)
class AddonPageRepositoryTest {
    private val harness = Harness()
    private val store = FakeInstalledAddonsStore()
    private val calls = FakeAddonHealthStore()
    private lateinit var repository: DefaultAddonRepository

    @Before
    fun setUp() {
        harness.start()
        repository =
            DefaultAddonRepository(
                store = store,
                database = harness.database,
                calls = calls,
                client = harness.client,
                clock = harness.clock,
                logger = harness.logger,
                defaultDispatcher = Dispatchers.Unconfined,
            )
    }

    @After fun tearDown() = harness.stop()

    private fun manifestJson(name: String) =
        """{"id":"org.example.$name","name":"$name","version":"1.0.0","types":["movie"],"resources":["catalog"],""" +
            """"catalogs":[{"type":"movie","id":"top","name":"Popular"}]}"""

    private suspend fun install(name: String) {
        harness.route("/$name/manifest.json", manifestJson(name))
        assertSuccess(repository.add(harness.urlOf(name).reveal() + "/manifest.json"))
    }

    @Test
    fun `a switched-off add-on stays listed in the settings but is not one the app asks`() = runBlocking {
        install("a")
        install("b")

        assertSuccess(repository.setEnabled(harness.urlOf("a"), enabled = false))

        assertEquals(listOf("a", "b"), repository.installed.first().map { it.manifest.name })
        assertEquals(listOf(false, true), repository.installed.first().map { it.isEnabled })
        assertEquals(listOf("b"), repository.addons.first().map { it.manifest.name })
    }

    @Test
    fun `switching an add-on back on lists it again in its place`() = runBlocking {
        install("a")
        install("b")
        repository.setEnabled(harness.urlOf("a"), enabled = false)

        repository.setEnabled(harness.urlOf("a"), enabled = true)

        assertEquals(listOf("a", "b"), repository.addons.first().map { it.manifest.name })
        assertEquals(
            listOf(InstalledAddon(harness.urlOf("a"), false), InstalledAddon(harness.urlOf("b"), false)),
            store.addons.first(),
        )
    }

    @Test
    fun `checking asks for the manifest now, even when it was fetched a moment ago`() = runBlocking {
        install("a")
        val before = harness.requestsTo("/a/manifest.json")

        assertSuccess(repository.check(harness.urlOf("a")))

        assertEquals(before + 1, harness.requestsTo("/a/manifest.json"))
    }

    @Test
    fun `checking an add-on that does not answer says so`() = runBlocking {
        install("a")
        harness.route("/a/manifest.json", "{}", code = 500)

        assertEquals(DomainError.Http(500), repository.check(harness.urlOf("a")).error())
    }

    @Test
    fun `health is what the recorded calls say, and unknown for an add-on never asked`() = runBlocking {
        val key = AddonKey.of(harness.urlOf("a"))
        assertEquals(AddonHealth.Unknown, repository.health(key).first())

        calls.update {
            mapOf(
                key to
                    listOf(
                        AddonCall(harness.clock.instant().minusSeconds(60), true, 400.milliseconds),
                        AddonCall(harness.clock.instant().minusSeconds(30), true, 800.milliseconds),
                    )
            )
        }

        val health = repository.health(key).first()
        assertEquals(true, health.connected)
        assertEquals(100, health.answeredPercent)
        assertEquals(800.milliseconds, health.usualAnswer)
    }

    @Test
    fun `removing an add-on forgets how it answered`() = runBlocking {
        install("a")
        val key = AddonKey.of(harness.urlOf("a"))
        calls.update { mapOf(key to listOf(AddonCall(harness.clock.instant(), true, 1.milliseconds))) }

        assertSuccess(repository.remove(harness.urlOf("a")))

        assertTrue(calls.calls.first().isEmpty())
    }
}
