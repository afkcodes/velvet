package codes.afk.velvet.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The probe over made-up servers, a second at a time: each second every busy connection brings what the server lets it,
 * and the read-ahead keeps as many pieces in flight as the probe asks for.
 */
class ConnectionProbeTest {
    private val probe = ConnectionProbe(trialMs = 15_000)
    private var nowMs = 0L
    private var bytes = 0L

    /** Runs the probe until it has chosen, [perSecond] saying what a second brings with that many connections. */
    private fun measure(perSecond: (connections: Int) -> Long): Int {
        repeat(MAX_SECONDS) {
            val running = probe.connections
            probe.update(nowMs, bytes, busy = running)
            nowMs += 1_000
            bytes += perSecond(running)
            probe.update(nowMs, bytes, busy = running)
            probe.chosen?.let {
                return it
            }
        }
        error("the probe never chose")
    }

    @Test
    fun `it tries one connection, then two, then four, about 15 seconds each`() {
        val tried = mutableListOf<Int>()

        measure { connections ->
            tried += connections
            connections * 200_000L
        }

        assertEquals(List(15) { 1 } + List(15) { 2 } + List(15) { 4 }, tried)
    }

    @Test
    fun `where a server caps each connection it chooses four`() {
        // archive.org's way: about 1.7 Mb/s a connection, however many there are.
        assertEquals(4, measure { connections -> connections * 212_500L })
    }

    @Test
    fun `where the connection is the limit, more connections don't help and it chooses one`() {
        assertEquals(1, measure { 3_000_000L })
    }

    @Test
    fun `it chooses the fewest within a tenth of the fastest`() {
        // Two are nearly as fast as four: two.
        assertEquals(2, measure { connections -> if (connections == 1) 1_000_000L else 1_900_000L + connections })
    }

    @Test
    fun `ties go to fewer connections`() {
        assertEquals(1, ConnectionProbe.choose(mapOf(1 to 1_000L, 2 to 1_000L, 4 to 1_000L)))
        assertEquals(1, ConnectionProbe.choose(mapOf(1 to 950L, 2 to 1_000L, 4 to 1_040L)))
        assertEquals(2, ConnectionProbe.choose(mapOf(1 to 800L, 2 to 1_000L, 4 to 1_100L)))
        assertEquals(4, ConnectionProbe.choose(mapOf(1 to 800L, 2 to 900L, 4 to 1_100L)))
    }

    @Test
    fun `time with fewer pieces in flight than the trial runs is not counted`() {
        probe.update(0, 0, busy = 1)
        probe.update(14_000, 1_400_000, busy = 1)
        // The trial is one connection: time with none in flight, at the window's end, waits.
        probe.update(14_000, 1_400_000, busy = 0)
        probe.update(60_000, 1_400_000, busy = 1)
        assertEquals(1, probe.connections)

        probe.update(61_000, 1_500_000, busy = 1)

        assertEquals(2, probe.connections)
        // Two are tried now; while only one piece is in flight, nothing counts.
        probe.update(200_000, 9_000_000, busy = 1)
        assertEquals(2, probe.connections)
        assertNull(probe.chosen)
    }

    private companion object {
        const val MAX_SECONDS = 1_000
    }
}
