package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.model.WatchProgress
import java.time.Instant
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A series' seasons and the episodes of the one shown. */
class EpisodesMappingTest {
    private fun episodes(
        detail: MetaDetail = series(),
        vararg progress: WatchProgress,
        chosen: Int? = null,
        fallback: Int? = null,
    ) = checkNotNull(episodesOf(detail, progress.toList(), chosen, fallback, Now))

    @Test
    fun `a movie has no episodes, nor a series that lists none`() {
        assertNull(episodesOf(movie(), emptyList(), null, null, Now))
        assertNull(episodesOf(series(seasons = 0), emptyList(), null, null, Now))
    }

    @Test
    fun `seasons are in order with the specials last`() {
        val shown = episodes(series(extra = listOf(episode("tt5", 0, 1))))

        assertEquals(listOf("Season 1", "Season 2", "Specials"), shown.seasons.map { it.label })
        assertEquals(listOf(1, 2, 0), shown.seasons.map { it.number })
    }

    @Test
    fun `each season says how many episodes it holds, for the seasons' picker`() {
        val shown = episodes(series(perSeason = 4, extra = listOf(episode("tt5", 0, 1))))

        assertEquals(listOf(4, 4, 1), shown.seasons.map { it.episodes })
    }

    @Test
    fun `the season shown is the one chosen, else the one Play plays in, else the first`() {
        assertEquals(2, episodes(chosen = 2, fallback = 1).season)
        assertEquals(2, episodes(chosen = 7, fallback = 2).season)
        assertEquals(1, episodes(chosen = null, fallback = null).season)
        assertEquals(0, episodes(series(seasons = 0, extra = listOf(episode("tt5", 0, 1)))).season)
    }

    @Test
    fun `the episodes are those of the season shown, each with its still, date, runtime and story`() {
        val shown = episodes(chosen = 2)

        assertEquals(listOf("tt5:2:1", "tt5:2:2", "tt5:2:3"), shown.episodes.map { it.videoId })
        val first = shown.episodes.first()
        assertEquals(1, first.number)
        assertEquals("Episode title 2.1", first.title)
        assertEquals("https://img.example.net/tt5-2-1.jpg", first.still)
        assertEquals("Oct 23 · 49 min", first.meta)
        assertEquals("What happens in 2.1.", first.overview)
        assertTrue(first.isOut)
    }

    @Test
    fun `an episode knows whether it was watched, is under way or not started`() {
        val shown =
            episodes(
                series(),
                seriesProgress("tt5:1:1", position = 49.minutes),
                seriesProgress("tt5:1:2", position = 18.minutes),
            )

        val (watched, started, fresh) = shown.episodes
        assertEquals(EpisodeProgress.Watched, watched.progress)
        assertEquals(EpisodeProgress.InProgress(0.36f, "32 min left"), started.progress)
        assertEquals(EpisodeProgress.Unwatched, fresh.progress)
    }

    @Test
    fun `an episode not out yet says so and can't be played`() {
        val upcoming = episode("tt5", 3, 1, releasedDaysAgo = -10)

        val shown = episodes(series(extra = listOf(upcoming)), chosen = 3).episodes.single()

        assertFalse(shown.isOut)
        assertEquals("Dec 2 · 49 min", shown.meta)
    }

    @Test
    fun `an episode without a title is called by its number, and one without a date by its runtime alone`() {
        val bare = Video("tt5:3:4", "tt5:3:4", 3, 4, released = null, thumbnail = null, overview = " ")

        val shown = episodes(series(extra = listOf(bare)), chosen = 3).episodes.single()

        assertEquals("Episode 4", shown.title)
        assertEquals("49 min", shown.meta)
        assertNull(shown.aired)
        assertNull(shown.overview)
        assertTrue(shown.isOut)
    }

    @Test
    fun `a TV card says the day an episode came out with its year, as the series mock does`() {
        val first = episodes(chosen = 2).episodes.first()

        assertEquals("23 Oct 2026", first.aired)
        assertEquals("9 Dec 2024", airedOf(Instant.parse("2024-12-09T05:00:00Z")))
    }

    @Test
    fun `dates in this year leave the year out`() {
        assertEquals("Jan 17", dateOf(Instant.parse("2026-01-17T05:00:00Z"), Now))
        assertEquals("Feb 18, 2022", dateOf(Instant.parse("2022-02-18T05:00:00Z"), Now))
    }
}
