package codes.afk.velvet.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The connection's sustained speed, measured from what the player downloads while it loads. */
class SustainedSpeedMeterTest {
    private val meter = SustainedSpeedMeter()

    /** The bytes a 25 Mb/s connection brings in [ms]. */
    private fun at25(ms: Long): Long = ms * 25_000_000 / 8 / 1_000

    /** Ticks each second from [fromMs] to [toMs] while loading at 25 Mb/s from [bytesAt], returning every sample. */
    private fun loadAt25(session: Long, fromMs: Long, toMs: Long, bytesAt: Long = 0): List<Long> =
        (fromMs..toMs step 1_000).mapNotNull { meter.update(session, it, bytesAt + at25(it - fromMs), loading = true) }

    @Test
    fun `ten seconds of loading make one sample of the speed`() {
        meter.update(0, 0, 0, loading = true)
        val samples = loadAt25(session = 0, fromMs = 3_000, toMs = 13_000)

        assertEquals(listOf(25_000_000L), samples)
    }

    @Test
    fun `the first three seconds of a video are left out`() {
        // The opening burst: 100 Mb/s for three seconds would lift the sample to 47.5 Mb/s if it counted.
        meter.update(0, 0, 0, loading = true)
        assertNull(meter.update(0, 3_000, 37_500_000, loading = true))

        val samples = loadAt25(session = 0, fromMs = 3_000, toMs = 13_000, bytesAt = 37_500_000)

        assertEquals(listOf(25_000_000L), samples)
    }

    @Test
    fun `time with a full buffer is not counted`() {
        meter.update(0, 0, 0, loading = true)
        meter.update(0, 3_000, 0, loading = true)
        // Five seconds of loading, then the buffer is full for a minute (nothing comes in), then five more.
        assertNull(meter.update(0, 8_000, at25(5_000), loading = false))
        assertNull(meter.update(0, 68_000, at25(5_000), loading = true))

        assertEquals(25_000_000L, meter.update(0, 73_000, at25(10_000), loading = true))
    }

    @Test
    fun `a window that has not filled says nothing, and the next fills on its own`() {
        meter.update(0, 0, 0, loading = true)
        meter.update(0, 3_000, 0, loading = true)

        assertNull(meter.update(0, 12_000, at25(9_000), loading = true))
        assertEquals(25_000_000L, meter.update(0, 13_000, at25(10_000), loading = true))
        // Five seconds at 25 Mb/s, then five at half that: the window says what it averaged, 18.75.
        assertNull(meter.update(0, 18_000, at25(15_000), loading = true))
        assertEquals(18_750_000L, meter.update(0, 23_000, at25(15_000) + at25(5_000) / 2, loading = true))
    }

    @Test
    fun `a new video starts the measurement again, with its own first three seconds left out`() {
        meter.update(0, 0, 0, loading = true)
        loadAt25(session = 0, fromMs = 3_000, toMs = 9_000)

        // The next episode is prepared at 20 s: what was counted of the last one is dropped.
        assertNull(meter.update(20_000, 20_000, at25(6_000), loading = true))
        assertNull(meter.update(20_000, 23_000, at25(6_000) + 37_500_000, loading = true))
        val samples = loadAt25(session = 20_000, fromMs = 23_000, toMs = 33_000, bytesAt = at25(6_000) + 37_500_000)

        assertEquals(listOf(25_000_000L), samples)
    }
}
