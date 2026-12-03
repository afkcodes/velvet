package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.FakePlayerChoicesRepository
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.startLookups
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.viewingLoader
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a Resume starts: the release its video last played on when it still can, else what Play would pick. */
class ReleasePickerResumeTest {
    private val streams = FakeStreamRepository()
    private val preferences = FakePreferencesRepository()
    private val holder = ChosenStreamHolder()
    private val choices = FakePlayerChoicesRepository()
    private val logger = FakeLogger()
    private val picker =
        ReleasePicker(
            streams,
            preferences,
            holder,
            FakePlaybackCapabilities(),
            viewingLoader(preferences),
            Dispatchers.Unconfined,
            startLookups(),
            TimeSource.Monotonic,
            choices,
            logger,
            Placeholders(),
        )
    private val aio = addon("AIOStreams", isAiostreams = true)
    private val other = addon("Other")

    private val ready4k =
        stream("[TB+] AIOStreams 4K", url = "https://cdn.example.net/a.mkv", bingeGroup = "aio|4k", filename = "a.mkv")
    private val ready1080 =
        stream(
            "[TB+] AIOStreams 1080p",
            url = "https://cdn.example.net/b.mkv",
            bingeGroup = "aio|hd",
            filename = "b.mkv",
        )
    private val download =
        stream(
            "[RD download] Other 4K",
            url = "https://cdn.example.net/c.mkv",
            bingeGroup = "other|4k",
            filename = "c.mkv",
        )
    private val otherReady =
        stream("[TB+] Other 1080p", url = "https://cdn.example.net/o.mkv", bingeGroup = "other|hd", filename = "o.mkv")

    private fun snapshot(vararg answers: Pair<Addon, List<Stream>>, pending: List<Addon> = emptyList()) =
        StreamResults(
            AddonResponses(answers.map { (addon, found) -> AddonResponse(addon, Outcome.Success(found)) }, pending),
            SearchDetails.NotConfigured,
        )

    private suspend fun lastPlayedOn(addon: Addon, stream: Stream, position: Int = 0) {
        choices.rememberRelease("tt1", playedReleaseOf(releaseOf(addon, position, stream, null)))
    }

    @Test
    fun `a Resume plays the release the video last played on, though Play would pick another`() = runTest {
        lastPlayedOn(aio, ready1080, position = 1)
        streams.respond("tt1", snapshot(aio to listOf(ready4k, ready1080)))

        assertTrue(picker.resume(ContentType.Movie, "tt1", "Dune"))

        assertSame(ready1080, holder.get("tt1")?.stream)
    }

    @Test
    fun `a Resume whose release the add-ons no longer offer plays Play's pick, and says why without a link`() =
        runTest {
            lastPlayedOn(aio, ready1080, position = 1)
            streams.respond("tt1", snapshot(aio to listOf(ready4k)))

            assertTrue(picker.resume(ContentType.Movie, "tt1", "Dune"))

            assertSame(ready4k, holder.get("tt1")?.stream)
            assertTrue(logger.lines.any { NotResumed.Gone.words in it })
            assertTrue(logger.lines.none { "cdn.example.net" in it || "b.mkv" in it })
        }

    @Test
    fun `a Resume whose release would need a download plays Play's pick`() = runTest {
        lastPlayedOn(other, download)
        streams.respond("tt1", snapshot(aio to listOf(ready4k), other to listOf(download)))

        assertTrue(picker.resume(ContentType.Movie, "tt1", "Dune"))

        assertSame(ready4k, holder.get("tt1")?.stream)
    }

    @Test
    fun `a Resume waits for its release's add-on, then plays it`() = runTest {
        lastPlayedOn(other, otherReady)
        streams.respond(
            "tt1",
            snapshot(aio to listOf(ready4k), pending = listOf(other)),
            snapshot(aio to listOf(ready4k), other to listOf(otherReady)),
        )

        assertTrue(picker.resume(ContentType.Movie, "tt1", "Dune"))

        assertSame(otherReady, holder.get("tt1")?.stream)
    }

    @Test
    fun `a Resume with nothing remembered plays Play's pick`() = runTest {
        streams.respond("tt1", snapshot(aio to listOf(ready4k, ready1080)))

        assertTrue(picker.resume(ContentType.Movie, "tt1", "Dune"))

        assertSame(ready4k, holder.get("tt1")?.stream)
    }
}
