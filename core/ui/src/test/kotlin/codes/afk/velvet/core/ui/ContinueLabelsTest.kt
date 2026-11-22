package codes.afk.velvet.core.ui

import codes.afk.velvet.core.testing.watchProgress
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContinueLabelsTest {
    @Test
    fun `an episode says its season and episode and what is left`() {
        val progress = watchProgress(videoId = "tt0903747:2:5", position = 14.minutes, duration = 45.minutes)
        assertEquals("S2 · E5 · 31 min left", continueLabel(progress))
    }

    @Test
    fun `a movie says only what is left, in hours past the first`() {
        val progress = watchProgress(videoId = "tt1", position = 54.minutes, duration = 2.hours)
        assertEquals("1 h 06 min left", continueLabel(progress))
    }

    @Test
    fun `time left is rounded up so it never reads zero while there is something to watch`() {
        val progress = watchProgress(position = 44.minutes + 20.seconds, duration = 45.minutes)
        assertEquals("1 min left", continueLabel(progress))
    }

    @Test
    fun `an unknown duration leaves the time out and a finished video has nothing left`() {
        assertEquals("S1 · E1", continueLabel(watchProgress("tt1:1:1", duration = 0.minutes, position = 3.minutes)))
        assertNull(timeLeftLabel(45.minutes, 45.minutes))
    }

    @Test
    fun `an id that is not an episode id is a movie`() {
        assertNull(episodeOf("tt1"))
        assertNull(episodeOf("tt1:one:two"))
        assertEquals(3 to 12, episodeOf("tt1:3:12"))
    }

    @Test
    fun `the fraction is how far in, never outside 0 to 1`() {
        assertEquals(0.25f, continueFraction(watchProgress(position = 25.minutes, duration = 100.minutes)), 0.001f)
        assertEquals(0f, continueFraction(watchProgress(position = 5.minutes, duration = 0.minutes)), 0f)
        assertEquals(1f, continueFraction(watchProgress(position = 120.minutes, duration = 100.minutes)), 0f)
    }
}
