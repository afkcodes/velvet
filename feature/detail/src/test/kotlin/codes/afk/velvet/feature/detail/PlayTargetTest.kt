package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.testing.watchProgress
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Play plays, and what its button says. */
class PlayTargetTest {
    private fun targetOf(detail: MetaDetail, vararg progress: WatchProgress) =
        playTargetOf(detail, progress.toList(), Now)

    @Test
    fun `a movie never played plays from the start`() {
        val target = checkNotNull(targetOf(movie()))

        assertEquals("tt1", target.videoId)
        assertFalse(target.resumes)
        assertEquals(PlayUi("tt1", "Play", line = null, progress = null), playUiOf(target))
    }

    @Test
    fun `a movie the viewer stopped in resumes, saying how long is left and how far in`() {
        val target =
            checkNotNull(targetOf(movie(), watchProgress("tt1", position = 136.minutes, duration = 167.minutes)))

        assertTrue(target.resumes)
        val play = playUiOf(target)
        assertEquals("Resume", play.label)
        assertEquals("31 min left", play.line)
        assertEquals(136f / 167f, checkNotNull(play.progress), 0.0001f)
    }

    @Test
    fun `a movie watched to the end plays again from the start`() {
        val target =
            checkNotNull(targetOf(movie(), watchProgress("tt1", position = 160.minutes, duration = 167.minutes)))

        assertFalse(target.resumes)
        assertEquals("Play", playUiOf(target).label)
    }

    @Test
    fun `a series never watched plays its first episode out, without saying which`() {
        val target = checkNotNull(targetOf(series()))

        assertEquals("tt5:1:1", target.videoId)
        assertEquals(PlayUi("tt5:1:1", "Play", line = null, progress = null), playUiOf(target))
    }

    @Test
    fun `a series resumes the episode the viewer was last in, with its season and episode, and its title and time left`() {
        val target =
            checkNotNull(
                targetOf(
                    series(),
                    seriesProgress("tt5:1:1", position = 50.minutes, minutesAgo = 90),
                    seriesProgress("tt5:2:3", position = 18.minutes, minutesAgo = 5),
                    seriesProgress("tt5:2:1", position = 10.minutes, minutesAgo = 60),
                )
            )

        assertEquals("tt5:2:3", target.videoId)
        val play = playUiOf(target)
        assertEquals("Resume", play.label)
        assertEquals("S2 · E3", play.episode)
        assertEquals("Episode title 2.3 · 32 min left", play.line)
        assertEquals(0.36f, checkNotNull(play.progress), 0.0001f)
    }

    @Test
    fun `after a finished episode the next one out and not watched plays, saying which`() {
        val target =
            checkNotNull(
                targetOf(
                    series(),
                    seriesProgress("tt5:1:3", position = 48.minutes, minutesAgo = 5),
                    seriesProgress("tt5:2:1", position = 50.minutes, minutesAgo = 400),
                )
            )

        assertEquals("tt5:2:2", target.videoId)
        assertEquals(
            PlayUi("tt5:2:2", "Play", line = "Up next · Episode title 2.2", progress = null, episode = "S2 · E2"),
            playUiOf(target),
        )
    }

    @Test
    fun `an episode that is not out yet is never next, and with nothing left the series starts over`() {
        val upcoming = episode("tt5", 2, 4, releasedDaysAgo = -7)
        val detail = series(extra = listOf(upcoming))

        val target = checkNotNull(targetOf(detail, seriesProgress("tt5:2:3", position = 49.minutes)))

        assertEquals("tt5:1:1", target.videoId)
        assertNull(playUiOf(target).line)
    }

    @Test
    fun `specials never decide where a series goes on`() {
        val special = episode("tt5", 0, 1)
        val target =
            checkNotNull(
                targetOf(
                    series(extra = listOf(special)),
                    seriesProgress("tt5:1:2", position = 20.minutes, minutesAgo = 60),
                    seriesProgress("tt5:0:1", position = 20.minutes, minutesAgo = 1),
                )
            )

        assertEquals("tt5:1:2", target.videoId)
    }

    @Test
    fun `an episode opened but not started plays from the start, saying which`() {
        val target = checkNotNull(targetOf(series(), seriesProgress("tt5:2:1", position = Duration.ZERO)))

        assertEquals(
            PlayUi("tt5:2:1", "Play", line = "Up next · Episode title 2.1", progress = null, episode = "S2 · E1"),
            playUiOf(target),
        )
    }

    @Test
    fun `resuming a video of unknown length draws no progress`() {
        val target = checkNotNull(targetOf(series(), seriesProgress("tt5:1:2", 10.minutes, duration = Duration.ZERO)))

        assertEquals(
            PlayUi("tt5:1:2", "Resume", line = "Episode title 1.2", progress = null, episode = "S1 · E2"),
            playUiOf(target),
        )
    }

    @Test
    fun `a series with no episode out has nothing to play`() {
        val detail = series(seasons = 0, extra = listOf(episode("tt5", 1, 1, releasedDaysAgo = -30)))

        assertNull(targetOf(detail))
        assertNull(targetOf(series(seasons = 0)))
    }

    @Test
    fun `episodes are numbered from their ids when the add-on gives no numbers, and sorted`() {
        val bare =
            listOf("tt5:2:1", "tt5:1:2", "tt5:1:1", "not-an-episode").map {
                Video(it, it, season = null, episode = null, released = null, thumbnail = null, overview = null)
            }

        val numbered = numberedEpisodes(series(seasons = 0, extra = bare))

        assertEquals(listOf("tt5:1:1", "tt5:1:2", "tt5:2:1"), numbered.map { it.video.id })
        assertEquals(listOf(1 to 1, 1 to 2, 2 to 1), numbered.map { it.season to it.number })
    }
}
