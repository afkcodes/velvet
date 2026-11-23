package codes.afk.velvet.core.datastore

import codes.afk.velvet.core.model.AddonCall
import codes.afk.velvet.core.model.AddonKey
import java.io.File
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AddonHealthStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var resets = 0

    @After fun tearDown() = scope.cancel()

    private fun store(file: File = File(folder.root, "h.json")) = addonHealthStore({ file }, scope) { resets++ }

    private val key = AddonKey("k1")
    private val call = AddonCall(Instant.parse("2026-11-23T10:00:00Z"), answered = true, elapsed = 420.milliseconds)

    @Test
    fun `a new store holds nothing`() = runTest {
        assertEquals(emptyMap<AddonKey, List<AddonCall>>(), store().calls.first())
    }

    @Test
    fun `the calls of every add-on are kept in order`() = runTest {
        val later = call.copy(at = call.at.plusSeconds(60), answered = false)
        val store = store()

        store.update { mapOf(key to listOf(call, later), AddonKey("k2") to listOf(call)) }

        assertEquals(listOf(call, later), store.calls.first().getValue(key))
        assertEquals(listOf(call), store.calls.first().getValue(AddonKey("k2")))
    }

    @Test
    fun `an unreadable file starts empty and says so`() = runTest {
        val file = File(folder.root, "broken.json").apply { writeText("{ not json") }

        assertEquals(emptyMap<AddonKey, List<AddonCall>>(), store(file).calls.first())
        assertTrue(resets > 0)
    }
}
