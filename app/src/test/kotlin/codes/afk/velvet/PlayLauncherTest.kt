package codes.afk.velvet

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Streams
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.stream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayLauncherTest {
    private val meta = FakeMetaRepository()
    private val holder = ChosenStreamHolder()
    private val launcher = PlayLauncher(VideoInfoLoader(meta), holder)

    private fun remember(videoId: String, title: String) =
        holder.set(ChosenStream(videoId, title, stream(), emptyList(), emptyList(), emptyList()))

    @Test
    fun `playing a movie opens its stream list under its name`() = runTest {
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1", "Dune")))

        assertEquals(Streams("movie", "tt1", "Dune"), launcher.forTitle(ContentType.Movie, "tt1"))
    }

    @Test
    fun `playing a series opens the stream list of its first episode`() = runTest {
        val first = Video("tt5:1:1", "Good News About Hell", 1, 1, null, null, null)
        meta.respond(
            ContentType.Series,
            "tt5",
            Outcome.Success(metaDetail("tt5", "Severance", ContentType.Series).copy(videos = listOf(first))),
        )

        assertEquals(Streams("series", "tt5:1:1", "Severance"), launcher.forTitle(ContentType.Series, "tt5"))
    }

    @Test
    fun `a title nobody knows opens nothing`() = runTest {
        assertNull(launcher.forTitle(ContentType.Movie, "tt404"))
    }

    @Test
    fun `resuming the release that is still remembered goes straight to the player`() = runTest {
        remember("tt1", "Dune")

        assertEquals(Player("movie", "tt1", "Dune"), launcher.forResume(ContentType.Movie, "tt1"))
    }

    @Test
    fun `resuming a video whose release is not remembered opens its stream list`() = runTest {
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1", "Dune")))
        remember("tt2", "Other")

        assertEquals(Streams("movie", "tt1", "Dune"), launcher.forResume(ContentType.Movie, "tt1"))
    }

    @Test
    fun `resuming something whose detail is not known still opens the list`() = runTest {
        assertEquals(Streams("movie", "tt404", "tt404"), launcher.forResume(ContentType.Movie, "tt404"))
    }
}
