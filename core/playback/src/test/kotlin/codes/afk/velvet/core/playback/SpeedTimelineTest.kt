package codes.afk.velvet.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The inner sink's clock mapped to the film's, across runs of one speed and one place in the film each. */
class SpeedTimelineTest {
    private val rate = 48_000
    private val normal: (Long) -> Long = { it }

    @Test
    fun `at normal speed the inner sink's clock is the film's from where the run starts`() {
        val timeline = SpeedTimeline()
        assertTrue(timeline.isEmpty)

        timeline.start(innerUs = 10_000_000, mediaUs = 10_000_000, rate)
        timeline.entered(rate)
        timeline.left(rate)

        assertEquals(10_000_000L, timeline.mediaUsAt(10_000_000, normal))
        assertEquals(10_500_000L, timeline.mediaUsAt(10_500_000, normal))
        assertEquals(11_000_000L, timeline.nextInnerUs)
        assertEquals(11_000_000L, timeline.nextMediaUs)
    }

    @Test
    fun `a closed run maps its whole length by its own counts, whatever the speed change says now`() {
        val timeline = SpeedTimeline()
        timeline.start(innerUs = 0, mediaUs = 0, rate)
        // A second of the film, out in 0.8 s at 1.25x.
        timeline.entered(rate)
        timeline.left(rate * 4 / 5)
        timeline.close()

        val ignored: (Long) -> Long = { error("a closed run maps by its counts") }
        assertEquals(500_000L, timeline.mediaUsAt(400_000, ignored))
        assertEquals(1_000_000L, timeline.mediaUsAt(800_000, ignored))
    }

    @Test
    fun `a new speed starts a run where the last ends, and the open one maps by the speed change's measure`() {
        val timeline = SpeedTimeline()
        timeline.start(innerUs = 0, mediaUs = 0, rate)
        timeline.entered(rate)
        timeline.left(rate)
        timeline.startWhereEnded(rate)
        timeline.entered(rate / 2)
        timeline.left(rate / 4)

        // Still in the first run: normal speed.
        assertEquals(900_000L, timeline.mediaUsAt(900_000) { error("not the open run") })
        // In the second, at 2x by the speed change's own measure.
        assertEquals(1_200_000L, timeline.mediaUsAt(1_100_000) { it * 2 })
        assertEquals(1_250_000L, timeline.nextInnerUs)
        assertEquals(1_500_000L, timeline.nextMediaUs)
    }

    @Test
    fun `a jump in the film starts a run at the new time where the inner clock goes on, the old one forgotten`() {
        val timeline = SpeedTimeline()
        timeline.start(innerUs = 0, mediaUs = 0, rate)
        timeline.entered(rate / 2)
        timeline.left(rate / 2)
        timeline.start(timeline.nextInnerUs, mediaUs = 30_000_000, rate)
        timeline.entered(rate)
        timeline.left(rate)

        assertEquals(400_000L, timeline.mediaUsAt(400_000, normal))
        assertEquals(30_000_000L, timeline.mediaUsAt(500_000, normal))
        assertEquals(30_250_000L, timeline.mediaUsAt(750_000, normal))
        // Played past, the first run is gone: the clock only goes forward until a flush.
        assertEquals(30_000_000L, timeline.mediaUsAt(400_000, normal))
    }

    @Test
    fun `a flush forgets every run`() {
        val timeline = SpeedTimeline()
        timeline.start(innerUs = 0, mediaUs = 0, rate)

        timeline.reset()

        assertTrue(timeline.isEmpty)
    }
}
