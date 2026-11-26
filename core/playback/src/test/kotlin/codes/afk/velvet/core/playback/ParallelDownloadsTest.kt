package codes.afk.velvet.core.playback

import codes.afk.velvet.core.model.HostConnections
import codes.afk.velvet.core.model.ParallelDownloading
import java.time.Duration
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** How many connections a read-ahead runs for its host, and what is learned and remembered of each host. */
class ParallelDownloadsTest {
    private val now = TEST_NOW
    private val memory = FakeParallelDownloadsMemory()
    private val parallel = parallelDownloads(memory)

    @Test
    fun `a host never measured is probed`() = runTest {
        assertNull(parallel.connectionsFor("archive.org"))
    }

    @Test
    fun `a host measured within a week runs what it served best, and one measured before is probed again`() = runTest {
        memory.hosts.value =
            mapOf(
                "archive.org" to HostConnections(4, now - Duration.ofDays(6)),
                "cdn.example.net" to HostConnections(2, now - Duration.ofDays(8)),
            )

        assertEquals(4, parallel.connectionsFor("archive.org"))
        assertNull(parallel.connectionsFor("cdn.example.net"))
    }

    @Test
    fun `a remembered number is kept between one and four`() = runTest {
        memory.hosts.value =
            mapOf("archive.org" to HostConnections(9, now), "cdn.example.net" to HostConnections(0, now))

        assertEquals(4, parallel.connectionsFor("archive.org"))
        assertEquals(1, parallel.connectionsFor("cdn.example.net"))
    }

    @Test
    fun `a measurement from the future is not trusted`() = runTest {
        memory.hosts.value = mapOf("archive.org" to HostConnections(4, now + Duration.ofDays(1)))

        assertNull(parallel.connectionsFor("archive.org"))
    }

    @Test
    fun `what was learned is remembered for the process and kept between runs`() = runTest {
        parallel.learned("archive.org", 4)

        assertEquals(mapOf("archive.org" to HostConnections(4, now)), memory.hosts.value)
        memory.hosts.value = emptyMap()
        assertEquals(4, parallel.connectionsFor("archive.org"))
    }

    @Test
    fun `with parallel downloading off it is one connection, always`() = runTest {
        memory.choice.value = ParallelDownloading.Off
        memory.hosts.value = mapOf("archive.org" to HostConnections(4, now))

        assertEquals(1, parallel.connectionsFor("archive.org"))
        assertEquals(1, parallel.connectionsFor("cdn.example.net"))
    }

    @Test
    fun `a host that refused more connections gets one for the rest of the run, others are as before`() = runTest {
        memory.hosts.value = mapOf("archive.org" to HostConnections(4, now))
        parallel.limit("archive.org")

        assertEquals(1, parallel.connectionsFor("archive.org"))
        assertNull(parallel.connectionsFor("cdn.example.net"))
        assertEquals(HostConnections(4, now), memory.hosts.value["archive.org"])
    }

    @Test
    fun `every tailnet host is learned, kept and limited as tailnet, never by its name`() = runTest {
        parallel.learned("box.fake-tailnet.ts.net", 4)

        assertEquals(mapOf("tailnet" to HostConnections(4, now)), memory.hosts.value)
        assertEquals(4, parallel.connectionsFor("100.101.102.103"))

        parallel.limit("100.64.0.1")
        assertEquals(1, parallel.connectionsFor("box.fake-tailnet.ts.net"))
        assertNull(parallel.connectionsFor("archive.org"))
    }

    @Test
    fun `a link with no host gets one connection`() = runTest {
        assertEquals(1, parallel.connectionsFor(null))
    }

    @Test
    fun `a probe's connections follow its trials, and its choice is told once`() {
        var nowMs = 0L
        val connections = Connections.probing(ConnectionProbe(trialMs = 1_000)) { nowMs }
        val wanted = mutableListOf(connections.wanted.value)

        repeat(3) {
            val running = connections.wanted.value
            connections.inFlight(running)
            nowMs += 1_000
            connections.received(running * 100_000L)
            wanted += connections.wanted.value
        }

        assertEquals(listOf(1, 2, 4, 4), wanted)
        assertEquals(4, connections.learned.value)
    }

    @Test
    fun `a limit during a probe drops it to one, and nothing is learned`() {
        var nowMs = 0L
        val connections = Connections.probing(ConnectionProbe(trialMs = 1_000)) { nowMs }
        connections.inFlight(1)
        nowMs += 1_000
        connections.received(100_000)
        assertEquals(2, connections.wanted.value)

        connections.limit()
        connections.inFlight(1)
        nowMs += 10_000
        connections.received(100_000)

        assertEquals(1, connections.wanted.value)
        assertNull(connections.learned.value)
    }

    @Test
    fun `a fixed number of connections stays as it is`() {
        val connections = Connections.fixed(2)
        connections.inFlight(2)
        connections.received(1_000_000)

        assertEquals(2, connections.wanted.value)
        assertNull(connections.learned.value)
    }
}
