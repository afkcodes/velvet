package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.SaidLength
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.testing.metaDetail
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Test

/** How long a video is said to be: only what the meta says of it, and of it alone. */
class VideoLengthTest {
    private val film = metaDetail("tt1").copy(runtime = "109 min")

    private fun episode(id: String, season: Int?) = Video(id, "Episode", season, 1, null, null, null)

    private val series =
        metaDetail("tt5", type = ContentType.Series)
            .copy(
                runtime = "45 min",
                videos = listOf(episode("tt5:1:1", 1), episode("tt5:0:1", 0), episode("tt5:9", null)),
            )

    @Test
    fun `a film's runtime is its own`() {
        assertEquals(SaidLength.Film(109.minutes), saidLengthOf(ContentType.Movie, "tt1", film))
        assertEquals(SaidLength.Film(null), saidLengthOf(ContentType.Movie, "tt1", film.copy(runtime = null)))
        assertEquals(SaidLength.Film(null), saidLengthOf(ContentType.Movie, "tt1", null))
    }

    @Test
    fun `a film's extra is not the film`() {
        val withExtra = film.copy(videos = listOf(episode("tt1", null), episode("tt1:trailer", null)))

        assertEquals(SaidLength.Film(109.minutes), saidLengthOf(ContentType.Movie, "tt1", withExtra))
        assertEquals(SaidLength.Unsaid, saidLengthOf(ContentType.Movie, "tt1:trailer", withExtra))
    }

    @Test
    fun `a regular episode has its series' typical runtime`() {
        assertEquals(SaidLength.Episode(45.minutes), saidLengthOf(ContentType.Series, "tt5:1:1", series))
    }

    @Test
    fun `nothing is said of a special, of an episode of no season, or of one the meta doesn't list`() {
        assertEquals(SaidLength.Unsaid, saidLengthOf(ContentType.Series, "tt5:0:1", series))
        assertEquals(SaidLength.Unsaid, saidLengthOf(ContentType.Series, "tt5:9", series))
        assertEquals(SaidLength.Unsaid, saidLengthOf(ContentType.Series, "tt5:7:7", series))
        assertEquals(SaidLength.Unsaid, saidLengthOf(ContentType.Series, "tt5:1:1", null))
    }

    @Test
    fun `nor of another type, such as a live channel`() {
        assertEquals(SaidLength.Unsaid, saidLengthOf(ContentType("tv"), "tt1", film))
    }
}
