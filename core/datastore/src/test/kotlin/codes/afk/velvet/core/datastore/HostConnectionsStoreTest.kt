package codes.afk.velvet.core.datastore

import codes.afk.velvet.core.model.HostConnections
import java.io.File
import java.time.Instant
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

class HostConnectionsStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var resets = 0
    private val measured = Instant.parse("2026-11-26T20:00:00Z")

    @After fun tearDown() = scope.cancel()

    private val file: File
        get() = File(folder.root, HOST_CONNECTIONS_FILE)

    @Test
    fun `nothing is known until a host is measured, and what was learned survives a restart`() = runTest {
        val firstRun = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = hostConnectionsStore({ file }, firstRun) { resets++ }
        assertTrue(store.hosts.first().isEmpty())

        store.update {
            it + ("archive.org" to HostConnections(4, measured)) + ("cdn.example.net" to HostConnections(1, measured))
        }
        firstRun.coroutineContext.job.cancelAndJoin()

        val again = hostConnectionsStore({ file }, scope) { resets++ }.hosts.first()
        assertEquals(
            mapOf("archive.org" to HostConnections(4, measured), "cdn.example.net" to HostConnections(1, measured)),
            again,
        )
        assertEquals(0, resets)
    }

    @Test
    fun `a file that does not read is told and starts with nothing known`() = runTest {
        file.writeText("not json")

        assertTrue(hostConnectionsStore({ file }, scope) { resets++ }.hosts.first().isEmpty())
        assertEquals(1, resets)
    }
}
