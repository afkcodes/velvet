package codes.afk.velvet.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How samples of a film settle its bars: three agreeing to zoom in, one to zoom back out. */
class BarsConsensusTest {
    private val consensus = BarsConsensus()

    @Test
    fun `three agreeing samples settle the bars, and two do not`() {
        assertFalse(consensus.add(sharp(SCOPE)))
        assertFalse(consensus.add(sharp(SCOPE)))
        assertNull(consensus.settled)

        assertTrue(consensus.add(sharp(SCOPE)))
        assertEquals(SCOPE, consensus.settled)
    }

    @Test
    fun `the bars settled are the smallest the agreeing samples saw`() {
        consensus.add(sharp(scope(.130f)))
        consensus.add(sharp(scope(.121f)))
        consensus.add(sharp(scope(.128f)))

        assertEquals(scope(.121f), consensus.settled)
    }

    @Test
    fun `a dark scene that makes a bar look larger does not keep the others from settling`() {
        consensus.add(sharp(SCOPE))
        consensus.add(sharp(scope(.2f)))
        consensus.add(sharp(SCOPE))
        consensus.add(sharp(SCOPE))

        assertEquals(SCOPE, consensus.settled)
    }

    @Test
    fun `samples that disagree on the smallest bars settle nothing`() {
        // An IMAX shot in a scope film: the picture fills the frame there.
        consensus.add(sharp(SCOPE))
        consensus.add(sharp(NONE))
        repeat(6) { assertFalse(consensus.add(sharp(SCOPE))) }

        assertNull(consensus.settled)
    }

    @Test
    fun `samples whose edges are not sharp never settle bars, but keep them from settling past what they saw`() {
        // A line of subtitles burned into the bottom bar.
        val subtitled = Bars(top = SCOPE.top, bottom = .04f, left = 0f, right = 0f)
        repeat(3) { consensus.add(PictureSample.Counted(SCOPE, sharp = false)) }
        assertNull(consensus.settled)

        consensus.add(PictureSample.Counted(subtitled, sharp = false))
        repeat(4) { consensus.add(sharp(SCOPE)) }

        assertNull(consensus.settled)
    }

    @Test
    fun `a new round keeps what settled and settles again only to smaller bars`() {
        repeat(3) { consensus.add(sharp(SCOPE)) }

        consensus.newRound()
        repeat(3) { consensus.add(sharp(scope(.2f))) }

        assertEquals(SCOPE, consensus.settled)
    }

    @Test
    fun `once settled, one sample that sees picture inside the bars widens them at once`() {
        repeat(3) { consensus.add(sharp(SCOPE)) }
        consensus.newRound()

        consensus.add(sharp(NONE))

        assertEquals(NONE, consensus.settled)
    }

    @Test
    fun `a sample within the agreement of the settled bars changes nothing`() {
        repeat(3) { consensus.add(sharp(SCOPE)) }
        consensus.newRound()

        consensus.add(sharp(scope(SCOPE.top - .01f)))

        assertEquals(SCOPE, consensus.settled)
    }

    @Test
    fun `a reset forgets the bars`() {
        repeat(3) { consensus.add(sharp(SCOPE)) }

        consensus.reset()

        assertNull(consensus.settled)
    }

    private fun sharp(bars: Bars) = PictureSample.Counted(bars, sharp = true)

    private companion object {
        /** A 2.39:1 picture in a 16:9 frame: 13 % of the frame above and below it. */
        val SCOPE = scope(.13f)
        val NONE = Bars(0f, 0f, 0f, 0f)

        fun scope(bar: Float) = Bars(top = bar, bottom = bar, left = 0f, right = 0f)
    }
}
