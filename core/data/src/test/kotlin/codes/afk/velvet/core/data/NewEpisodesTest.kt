package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.watchProgress
import codes.afk.velvet.core.testing.watchedTitle
import java.time.Instant
import kotlin.time.Duration.Companion.days
import kotlin.time.toJavaDuration
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class NewEpisodesTest {
    private val now = FixedClock.DEFAULT_START

    private fun episode(season: Int?, number: Int?, daysAgo: Long? = 30) =
        Video(
            id = "tt1:$season:$number",
            title = "E$number",
            season = season,
            episode = number,
            released = daysAgo?.let { now.minus(it.days.toJavaDuration()) },
            thumbnail = null,
            overview = null,
        )

    private fun newAfter(last: String, vararg videos: Video, at: Instant = now) =
        hasNewEpisode(videos.toList(), last, at)

    @Test
    fun `a released episode after the last watched one is new`() {
        assertEquals(true, newAfter("tt1:1:2", episode(1, 1), episode(1, 2), episode(1, 3)))
    }

    @Test
    fun `a later season counts, whatever its episode number`() {
        assertEquals(true, newAfter("tt1:1:8", episode(1, 8), episode(2, 1)))
    }

    @Test
    fun `nothing after the last watched episode is not new`() {
        assertEquals(false, newAfter("tt1:1:3", episode(1, 1), episode(1, 2), episode(1, 3)))
    }

    @Test
    fun `an episode that is not out yet is not new`() {
        assertEquals(false, newAfter("tt1:1:1", episode(1, 1), episode(1, 2, daysAgo = -7)))
    }

    @Test
    fun `an episode with no release date is not claimed as new`() {
        assertEquals(false, newAfter("tt1:1:1", episode(1, 1), episode(1, 2, daysAgo = null)))
    }

    @Test
    fun `specials are not new episodes`() {
        assertEquals(false, newAfter("tt1:1:1", episode(1, 1), episode(0, 1)))
    }

    @Test
    fun `an id that is no episode id claims nothing`() {
        assertEquals(false, newAfter("tt1", episode(1, 1)))
    }

    @Test
    fun `the checker reads the cached meta, and only for series`() = runBlocking {
        val meta = FakeMetaRepository()
        val detail = metaDetail("tt1", type = ContentType.Series).copy(videos = listOf(episode(1, 1), episode(1, 2)))
        meta.respond(ContentType.Series, "tt1", Outcome.Success(detail))
        val checker = NewEpisodeChecker(meta, FixedClock())
        val series = watchProgress("tt1:1:1", watchedTitle("tt1", ContentType.Series))

        assertEquals(true, checker.hasNewEpisode(series))
        assertEquals(false, checker.hasNewEpisode(watchProgress("tt1", watchedTitle("tt1"))))
    }

    @Test
    fun `a title no add-on knows is not claimed to have a new episode`() = runBlocking {
        val checker = NewEpisodeChecker(FakeMetaRepository(), FixedClock())

        assertEquals(false, checker.hasNewEpisode(watchProgress("tt9:1:1", watchedTitle("tt9", ContentType.Series))))
    }

    @Test
    fun `a meta failure is not a new episode`() = runBlocking {
        val meta = FakeMetaRepository()
        meta.respond(ContentType.Series, "tt1", Outcome.Failure(DomainError.Network))
        val checker = NewEpisodeChecker(meta, FixedClock())

        assertEquals(false, checker.hasNewEpisode(watchProgress("tt1:1:1", watchedTitle("tt1", ContentType.Series))))
    }
}
