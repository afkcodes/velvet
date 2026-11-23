package codes.afk.velvet.core.model

import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTest {
    private fun at(position: Duration, duration: Duration = 100.minutes) =
        WatchProgress(
            videoId = "tt1",
            title = WatchedTitle("tt1", ContentType.Movie, "Title", poster = null),
            position = position,
            duration = duration,
            updatedAt = Instant.EPOCH,
        )

    @Test
    fun `a video is watched from ninety percent of its duration`() {
        assertFalse(at(89.minutes + 59.seconds).isWatched)
        assertTrue(at(90.minutes).isWatched)
        assertTrue(at(100.minutes).isWatched)
    }

    @Test
    fun `a video whose duration is unknown is never watched`() {
        assertFalse(at(500.minutes, duration = Duration.ZERO).isWatched)
    }

    @Test
    fun `a video is in progress once started and until it is watched`() {
        assertFalse(at(Duration.ZERO).isInProgress)
        assertTrue(at(1.seconds).isInProgress)
        assertTrue(at(89.minutes).isInProgress)
        assertFalse(at(90.minutes).isInProgress)
        assertTrue(at(30.minutes, duration = Duration.ZERO).isInProgress)
    }
}
