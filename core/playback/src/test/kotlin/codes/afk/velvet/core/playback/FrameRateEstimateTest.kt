package codes.afk.velvet.core.playback

import kotlin.math.roundToLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A frame rate told from the times of a video's first samples, as a Matroska file without DefaultDuration gives them:
 * to the millisecond and in decode order, B-frames after the frame they come before on screen.
 */
class FrameRateEstimateTest {
    private val nominal = listOf(24_000f / 1001f, 24f, 25f, 30_000f / 1001f, 30f, 50f, 60_000f / 1001f, 60f)

    /** [count] frames at [rate], each at its time rounded to [tickUs], in the decode order of I P B B, P B B, ... */
    private fun decodeOrder(rate: Double, count: Int, tickUs: Long = 1_000, startUs: Long = 0): List<Long> {
        val shown = List(count) { startUs + (it * 1e6 / rate / tickUs).roundToLong() * tickUs }
        val order = mutableListOf(0)
        for (first in 1 until count step 3) {
            listOf(first + 2, first, first + 1).filter { it < count }.forEach(order::add)
        }
        return order.map(shown::get)
    }

    private fun estimateOf(times: List<Long>): FrameRateEstimate = FrameRateEstimate().apply { times.forEach(::add) }

    /** Feeds [times] one by one, checking that a rate, whenever there is one, is [expected]; returns the estimate. */
    private fun neverWrong(times: List<Long>, expected: Float?): FrameRateEstimate {
        val estimate = FrameRateEstimate()
        for (time in times) {
            estimate.add(time)
            if (estimate.rate != null) assertEquals(expected, estimate.rate)
        }
        return estimate
    }

    @Test
    fun `each nominal rate is told from millisecond times in decode order, and never mistaken for its neighbour`() {
        for (rate in nominal) {
            val estimate = neverWrong(decodeOrder(rate.toDouble(), count = (rate * 3.5f).toInt()), expected = rate)

            assertTrue("$rate", estimate.decided)
            assertEquals(rate, estimate.rate)
        }
    }

    @Test
    fun `a rate is told within three seconds of frames`() {
        for (rate in nominal) {
            val frames = (rate * 3).toInt() + FrameRateEstimate.REORDER_FRAMES + 1

            assertEquals("$rate", rate, estimateOf(decodeOrder(rate.toDouble(), frames)).rate)
        }
    }

    @Test
    fun `nothing is told from less than two seconds of frames`() {
        val estimate = estimateOf(decodeOrder(25.0, count = 50 + FrameRateEstimate.REORDER_FRAMES))

        assertFalse(estimate.decided)
        assertNull(estimate.rate)
    }

    @Test
    fun `times to the microsecond are told as soon as two seconds of frames are in`() {
        val frames = 48 + FrameRateEstimate.REORDER_FRAMES + 1

        assertEquals(24_000f / 1001f, estimateOf(decodeOrder(24_000 / 1001.0, frames, tickUs = 1)).rate)
    }

    @Test
    fun `frames that start late in the film are told alike`() {
        val times = decodeOrder(30_000 / 1001.0, count = 105, startUs = 5_403_000_000)

        assertEquals(30_000f / 1001f, estimateOf(times).rate)
    }

    @Test
    fun `a variable rate is never taken for one rate`() {
        // A second at 24, then 30: every interval is a nominal one, but no one rate fits them all.
        val times = List(24) { it * 41_667L } + List(120) { 1_000_000L + it * 33_333L }

        val estimate = neverWrong(times, expected = null)

        assertTrue(estimate.decided)
        assertNull(estimate.rate)
    }

    @Test
    fun `a missing frame leaves the rate unknown`() {
        val times = decodeOrder(25.0, count = 120).filter { it != 1_000_000L }

        val estimate = neverWrong(times, expected = null)

        assertTrue(estimate.decided)
        assertNull(estimate.rate)
    }

    @Test
    fun `a rate that isn't one of the nominal ones stays unknown`() {
        for (rate in listOf(48.0, 100.0, 120.0, 15.0)) {
            val estimate = neverWrong(decodeOrder(rate, count = (rate * 4).toInt()), expected = null)

            assertTrue("$rate", estimate.decided)
            assertNull("$rate", estimate.rate)
        }
    }

    @Test
    fun `times that don't move on leave it unknown`() {
        val estimate = estimateOf(List(FrameRateEstimate.MAX_FRAMES) { 0L })

        assertTrue(estimate.decided)
        assertNull(estimate.rate)
    }

    @Test
    fun `a restart forgets the frames before`() {
        val estimate = estimateOf(decodeOrder(25.0, count = 40))

        estimate.restart()
        decodeOrder(24.0, count = 90, startUs = 600_000_000).forEach(estimate::add)

        assertEquals(24f, estimate.rate)
    }

    @Test
    fun `giving up leaves it decided with no rate, and later frames change nothing`() {
        val estimate = estimateOf(decodeOrder(25.0, count = 20))

        estimate.giveUp()
        decodeOrder(25.0, count = 100, startUs = 1_000_000).forEach(estimate::add)

        assertTrue(estimate.decided)
        assertNull(estimate.rate)
    }
}
