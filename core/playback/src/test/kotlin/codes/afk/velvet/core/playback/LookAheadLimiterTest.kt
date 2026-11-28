package codes.afk.velvet.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The peak limiter on its own: what it promises about letting go. */
class LookAheadLimiterTest {
    @Test
    fun `after a peak it lets go entirely, so the sound is untouched again`() {
        for (rate in listOf(44_100, 48_000)) {
            for (depth in listOf(.25f, .5f, .9f, .99f)) {
                val limiter = LookAheadLimiter(SoundShaper.framesIn(SoundShaper.LOOKAHEAD_S, rate), rate)
                limiter.next(depth)

                // The release is 80 ms; well within two seconds nothing at all is left of it.
                var given = 0f
                repeat(2 * rate) { given = limiter.next(1f) }

                assertTrue("$rate Hz after $depth: still limiting", limiter.isIdle)
                assertEquals(1f, given)
            }
        }
    }
}
