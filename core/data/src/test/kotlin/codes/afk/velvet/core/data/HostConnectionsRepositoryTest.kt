package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.HostConnections
import codes.afk.velvet.core.testing.FakeHostConnectionsStore
import codes.afk.velvet.core.testing.FakeLogger
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How many connections each host served fastest, kept between runs for the player's read-ahead. */
class HostConnectionsRepositoryTest {
    private val store = FakeHostConnectionsStore()
    private val logger = FakeLogger()
    private val hosts = DefaultHostConnectionsRepository(store, logger)
    private val measured = Instant.parse("2026-11-26T20:00:00Z")

    @Test
    fun `a host is unknown until it is measured, and then its connections are remembered`() = runTest {
        assertNull(hosts.remembered("archive.org"))

        hosts.remember("archive.org", HostConnections(4, measured))

        assertEquals(HostConnections(4, measured), hosts.remembered("archive.org"))
        assertNull(hosts.remembered("cdn.example.net"))
    }

    @Test
    fun `a host measured again keeps only the newest answer`() = runTest {
        hosts.remember("archive.org", HostConnections(4, measured))
        hosts.remember("archive.org", HostConnections(2, measured.plusSeconds(60)))

        assertEquals(mapOf("archive.org" to HostConnections(2, measured.plusSeconds(60))), store.hosts.first())
    }

    @Test
    fun `it keeps the hosts measured last, the one stored longest ago going first`() = runTest {
        repeat(HOST_CONNECTIONS_KEPT + 1) { hosts.remember("host$it.example", HostConnections(1, measured)) }

        val kept = store.hosts.first()
        assertEquals(HOST_CONNECTIONS_KEPT, kept.size)
        assertNull(kept["host0.example"])
        assertEquals(HostConnections(1, measured), kept["host$HOST_CONNECTIONS_KEPT.example"])
    }

    @Test
    fun `a host that can't be written is only logged`() = runTest {
        store.failWith = IOException("disk full")

        hosts.remember("archive.org", HostConnections(4, measured))

        assertNull(hosts.remembered("archive.org"))
        assertTrue(logger.lines.single().startsWith("W/"))
    }
}
