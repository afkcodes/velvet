package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.streamResults
import codes.afk.velvet.core.testing.viewingLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseMatchTest {
    private val aio = addon("AIOStreams")
    private val torrentio = addon("Torrentio")

    private fun release(from: Addon, stream: Stream, position: Int = 0): Release =
        releaseOf(from, position, stream, detail = null)

    private fun chosen(stream: Stream, release: Release? = null) =
        ChosenStream("tt1", "Dune", stream, emptyList(), emptyList(), emptyList(), release)

    private val failedStream =
        stream("old", url = "https://cdn.example.net/old", bingeGroup = "g", filename = "Dune.2160p.mkv")
    private val failed = chosen(failedStream, release(aio, failedStream))

    @Test
    fun `the same binge group and file name is the same release, whatever its link`() {
        val fresh =
            release(
                aio,
                stream("new", url = "https://cdn.example.net/new", bingeGroup = "g", filename = "Dune.2160p.mkv"),
            )

        assertEquals(fresh, listOf(fresh).sameReleaseAs(failed))
    }

    @Test
    fun `the same name and size is the same release`() {
        val old = stream("old", url = "https://cdn.example.net/old", filename = "Dune.2160p.mkv", videoSize = 5_000)
        val fresh =
            release(
                aio,
                stream("new", url = "https://cdn.example.net/new", filename = "Dune.2160p.mkv", videoSize = 5_000),
            )

        assertEquals(fresh, listOf(fresh).sameReleaseAs(chosen(old, release(aio, old))))
    }

    @Test
    fun `a binge group alone, or a file name alone, is not enough`() {
        val sameGroup = release(aio, stream("g", bingeGroup = "g", filename = "Dune.1080p.mkv"))
        val sameFile = release(aio, stream("f", bingeGroup = "other", filename = "Dune.2160p.mkv"))

        assertNull(listOf(sameGroup, sameFile).sameReleaseAs(failed))
    }

    @Test
    fun `a name without a size, or a size without a name, is not enough`() {
        val old = stream("old", filename = "Dune.2160p.mkv", videoSize = 5_000)
        val sameSizeOtherName = release(aio, stream("a", filename = "Dune.1080p.mkv", videoSize = 5_000))
        val sameNameNoSize = release(aio, stream("b", filename = "Dune.2160p.mkv"))

        assertNull(listOf(sameSizeOtherName, sameNameNoSize).sameReleaseAs(chosen(old, release(aio, old))))
    }

    @Test
    fun `the add-on that offered the release is preferred, then any other`() {
        val other = release(torrentio, stream("t", bingeGroup = "g", filename = "Dune.2160p.mkv"), position = 0)
        val own = release(aio, stream("a", bingeGroup = "g", filename = "Dune.2160p.mkv"), position = 3)

        assertEquals(own, listOf(other, own).sameReleaseAs(failed))
        assertEquals(other, listOf(other).sameReleaseAs(failed))
    }

    @Test
    fun `among equals the ranking's first wins`() {
        val a = release(aio, stream("a", bingeGroup = "g", filename = "Dune.2160p.mkv"), position = 0)
        val b = release(aio, stream("b", bingeGroup = "g", filename = "Dune.2160p.mkv"), position = 1)

        assertEquals(a, listOf(a, b).sameReleaseAs(failed))
    }

    @Test
    fun `a release chosen without its add-on's facts is matched by the stream's own hints`() {
        val fresh = release(torrentio, stream("new", bingeGroup = "g", filename = "Dune.2160p.mkv"))

        assertEquals(fresh, listOf(fresh).sameReleaseAs(chosen(failedStream)))
    }

    @Test
    fun `nothing matches when the release is gone`() {
        val different = release(aio, stream("x", bingeGroup = "z", filename = "Other.mkv"))

        assertNull(listOf(different).sameReleaseAs(failed))
        assertNull(emptyList<Release>().sameReleaseAs(failed))
    }

    @Test
    fun `the finder asks the add-ons again and returns the fresh release`() = runBlocking {
        val streams = FakeStreamRepository()
        val fresh = stream("new", url = "https://cdn.example.net/new", bingeGroup = "g", filename = "Dune.2160p.mkv")
        streams.respond("tt1", streamResults(aio, stream("other", bingeGroup = "z"), fresh))

        val again =
            ReleaseFinder(streams, viewingLoader(), FakePlaybackCapabilities(), Dispatchers.Unconfined, Placeholders())
                .again(ContentType.Movie, "tt1", failed)

        assertEquals(fresh.source, again?.stream?.source)
    }
}
