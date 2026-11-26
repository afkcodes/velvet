package codes.afk.velvet.core.datastore

import codes.afk.velvet.core.model.Transport
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ConnectionSpeedStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var resets = 0

    @After fun tearDown() = scope.cancel()

    private val file: File
        get() = File(folder.root, CONNECTION_SPEED_FILE)

    @Test
    fun `no speed is known until one is set, and the speeds survive a restart`() = runTest {
        val firstRun = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = connectionSpeedStore({ file }, firstRun) { resets++ }
        assertTrue(store.speeds.first().isEmpty())

        store.update { it + (Transport.Wifi to 25_000_000L) + (Transport.Cellular to 8_000_000L) }
        firstRun.coroutineContext.job.cancelAndJoin()

        val again = connectionSpeedStore({ file }, scope) { resets++ }.speeds.first()
        assertEquals(mapOf(Transport.Wifi to 25_000_000L, Transport.Cellular to 8_000_000L), again)
        assertEquals(0, resets)
    }

    @Test
    fun `a kind of network this version doesn't know is left out`() = runTest {
        file.writeText("""{"bitsPerSecond":{"Wifi":25000000,"Satellite":2000000}}""")

        assertEquals(
            mapOf(Transport.Wifi to 25_000_000L),
            connectionSpeedStore({ file }, scope) { resets++ }.speeds.first(),
        )
    }

    @Test
    fun `a file that does not read is told and starts with no speed`() = runTest {
        file.writeText("not json")

        assertTrue(connectionSpeedStore({ file }, scope) { resets++ }.speeds.first().isEmpty())
        assertEquals(1, resets)
    }
}
