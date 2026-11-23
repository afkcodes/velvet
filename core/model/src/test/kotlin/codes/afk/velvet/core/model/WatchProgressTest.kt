package codes.afk.velvet.core.model

import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Test

class WatchProgressTest {
    private fun progress(position: Duration, duration: Duration) =
        WatchProgress("tt1", WatchedTitle("tt1", ContentType.Movie, "Title", null), position, duration, Instant.EPOCH)

    @Test
    fun `a video is finished from ninety percent of its length`() {
        assertEquals(false, progress(89.minutes, 100.minutes).isWatched)
        assertEquals(true, progress(90.minutes, 100.minutes).isWatched)
        assertEquals(true, progress(100.minutes, 100.minutes).isWatched)
    }

    @Test
    fun `a video of unknown length is never finished`() {
        assertEquals(false, progress(10.minutes, Duration.ZERO).isWatched)
    }
}
