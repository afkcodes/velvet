package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.testing.FixedClock
import java.time.Instant
import kotlin.time.Duration.Companion.days
import kotlin.time.toJavaDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextEpisodeTest {
    private val now = FixedClock.DEFAULT_START

    private fun episode(season: Int?, number: Int?, daysAgo: Long? = 30): Video =
        Video(
            id = "tt1:$season:$number",
            title = "E$number",
            season = season,
            episode = number,
            released = daysAgo?.let { now.minus(it.days.toJavaDuration()) },
            thumbnail = null,
            overview = null,
        )

    private fun next(last: String, vararg videos: Video, at: Instant = now) =
        nextEpisodeAfter(videos.toList(), last, at)?.id

    @Test
    fun `the next episode is the one right after, in any order of the list`() {
        assertEquals("tt1:1:3", next("tt1:1:2", episode(1, 4), episode(1, 3), episode(1, 2), episode(1, 1)))
    }

    @Test
    fun `after the last episode of a season comes the first of the next`() {
        assertEquals("tt1:2:1", next("tt1:1:8", episode(1, 8), episode(2, 1), episode(2, 2)))
    }

    @Test
    fun `an episode with no release date counts, one that is yet to come does not`() {
        assertEquals("tt1:1:3", next("tt1:1:2", episode(1, 3, daysAgo = null)))
        assertNull(next("tt1:1:2", episode(1, 3, daysAgo = -5)))
    }

    @Test
    fun `specials are skipped`() {
        assertNull(next("tt1:1:8", episode(0, 1)))
    }

    @Test
    fun `the last episode has no next, and a movie id has none`() {
        assertNull(next("tt1:1:3", episode(1, 3), episode(1, 2)))
        assertNull(next("tt1", episode(1, 1)))
    }
}
