package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.metaDetail
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoInfoLoaderTest {
    private val meta = FakeMetaRepository()
    private val loader = VideoInfoLoader(meta)

    private fun video(id: String, season: Int?, episode: Int?, title: String = "Episode $episode") =
        Video(
            id,
            title,
            season,
            episode,
            released = null,
            thumbnail = "https://img.example.net/$id.jpg",
            overview = null,
        )

    private val show =
        metaDetail("tt5", "Severance", ContentType.Series)
            .copy(
                background = "https://img.example.net/tt5-bg.jpg",
                videos =
                    listOf(
                        video("tt5:1:2", 1, 2, "Half Loop"),
                        video("tt5:0:1", 0, 1, "Special"),
                        video("tt5:1:1", 1, 1, "Good News About Hell"),
                    ),
            )

    @Test
    fun `a movie is described by its own meta`() = runTest {
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1", "Dune")))

        val info = loader.info(ContentType.Movie, "tt1")

        assertEquals(VideoInfo("tt1", "tt1", "Dune", "https://img.example.net/tt1.jpg", null, episode = null), info)
    }

    @Test
    fun `an episode is described with its season, number and title`() = runTest {
        meta.respond(ContentType.Series, "tt5", Outcome.Success(show))

        val info = loader.info(ContentType.Series, "tt5:1:1")!!

        assertEquals("Severance", info.name)
        assertEquals("tt5", info.titleId)
        assertEquals(EpisodeInfo(season = 1, number = 1, title = "Good News About Hell"), info.episode)
    }

    @Test
    fun `an episode the add-on does not list still gets its season and number from the id`() = runTest {
        meta.respond(ContentType.Series, "tt5", Outcome.Success(show))

        val info = loader.info(ContentType.Series, "tt5:3:7")!!

        assertEquals(EpisodeInfo(season = 3, number = 7, title = null), info.episode)
    }

    @Test
    fun `nothing is known when no add-on has the title`() = runTest {
        meta.respond(ContentType.Movie, "tt9", Outcome.Failure(DomainError.NotFound))

        assertNull(loader.info(ContentType.Movie, "tt9"))
    }

    @Test
    fun `a movie plays itself and a series starts at its first episode, specials aside`() = runTest {
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1", "Dune")))
        meta.respond(ContentType.Series, "tt5", Outcome.Success(show))

        assertEquals("tt1", loader.defaultVideo(ContentType.Movie, "tt1")?.videoId)
        assertEquals("tt5:1:1", loader.defaultVideo(ContentType.Series, "tt5")?.videoId)
    }

    @Test
    fun `an episode says its season, number and title, as much as is known`() {
        assertEquals("S2 · E3 · Live Free and Die", EpisodeInfo(2, 3, "Live Free and Die").label)
        assertEquals("S2 · E3", EpisodeInfo(2, 3, null).label)
        assertEquals("E3", EpisodeInfo(null, 3, " ").label)
        assertNull(EpisodeInfo(null, null, null).label)
    }

    @Test
    fun `a series without episodes has nothing to play`() = runTest {
        meta.respond(ContentType.Series, "tt6", Outcome.Success(metaDetail("tt6", type = ContentType.Series)))

        assertNull(loader.defaultVideo(ContentType.Series, "tt6"))
    }
}
