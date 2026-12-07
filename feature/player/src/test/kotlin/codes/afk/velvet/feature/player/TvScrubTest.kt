package codes.afk.velvet.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

/** How far Left and Right move the TV's scrub: 10 s a press, faster the longer the key is held, inside the film. */
class TvScrubTest {
    @Test
    fun `a press moves ten seconds`() {
        assertEquals(SEEK_STEP_MS, scrubStepMs(heldMs = 0))
        assertEquals(60_000L + SEEK_STEP_MS, scrubbedMs(60_000, forward = true, heldMs = 0, durationMs = LENGTH_MS))
        assertEquals(60_000L - SEEK_STEP_MS, scrubbedMs(60_000, forward = false, heldMs = 0, durationMs = LENGTH_MS))
    }

    @Test
    fun `held, it keeps ten seconds a step for its first second and a half`() {
        assertEquals(SEEK_STEP_MS, scrubStepMs(heldMs = 1_499))
    }

    @Test
    fun `held longer, the steps grow to thirty seconds, then a minute`() {
        assertEquals(30_000L, scrubStepMs(heldMs = 1_500))
        assertEquals(30_000L, scrubStepMs(heldMs = 3_499))
        assertEquals(60_000L, scrubStepMs(heldMs = 3_500))
        assertEquals(60_000L, scrubStepMs(heldMs = 60_000))
    }

    @Test
    fun `a scrub stays inside the film`() {
        assertEquals(0L, scrubbedMs(4_000, forward = false, heldMs = 0, durationMs = LENGTH_MS))
        assertEquals(LENGTH_MS, scrubbedMs(LENGTH_MS - 4_000, forward = true, heldMs = 0, durationMs = LENGTH_MS))
    }

    private companion object {
        const val LENGTH_MS = 2 * 60 * 60_000L
    }
}
