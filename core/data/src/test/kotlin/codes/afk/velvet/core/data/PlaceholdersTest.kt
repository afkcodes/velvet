package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.addons.PlayingRelease
import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.FakePlayerChoicesRepository
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.startLookups
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.viewingLoader
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Placeholders seen are kept in mind by what they are, and nothing picks them again by itself. */
class PlaceholdersTest {
    private val placeholders = Placeholders()
    private val streams = FakeStreamRepository()
    private val preferences = FakePreferencesRepository()
    private val meta = FakeMetaRepository()
    private val choices = FakePlayerChoicesRepository()
    private val holder = ChosenStreamHolder()
    private val logger = FakeLogger()
    private val viewings = viewingLoader(preferences, meta = meta)
    private val finder =
        ReleaseFinder(streams, viewings, FakePlaybackCapabilities(), Dispatchers.Unconfined, placeholders)
    private val picker =
        ReleasePicker(
            streams,
            preferences,
            holder,
            FakePlaybackCapabilities(),
            viewings,
            Dispatchers.Unconfined,
            startLookups(),
            TimeSource.Monotonic,
            choices,
            logger,
            placeholders,
        )

    private val aio = addon("AIOStreams", isAiostreams = true)
    private val torrentio = addon("Torrentio")

    private fun named(name: String, sign: String = "[RD+]", size: String = "8 GB", link: String = name): Stream =
        stream(
            "$sign $name",
            url = "https://cdn.example.net/$link.mkv",
            description = "Dune.2021.1080p.$name\n💾 $size",
            bingeGroup = "group-$name",
            filename = "Dune.2021.1080p.$name.mkv",
        )

    private val a = named("A")
    private val b = named("B")
    private val c = named("C")
    private val download = named("D", sign = "[RD download]")

    private fun Stream.from(addon: Addon): Release = releaseOf(addon, 0, this, null, 2.hours)

    private fun saw(stream: Stream, addon: Addon = torrentio, videoId: String = "tt1", clip: Duration = 30.seconds) =
        placeholders.add(stream.from(addon).toChosen(videoId, "Dune", PlaybackPreferences()), clip)

    private fun offering(vararg answers: Pair<Addon, List<Stream>>, pending: List<Addon> = emptyList()) =
        StreamResults(
            AddonResponses(answers.map { (addon, found) -> AddonResponse(addon, Outcome.Success(found)) }, pending),
            SearchDetails.NotConfigured,
        )

    private fun offered(vararg found: Stream, videoId: String = "tt1") =
        streams.respond(videoId, offering(torrentio to found.toList()))

    private operator fun SeenPlaceholders.contains(stream: Stream) = stream.from(torrentio) in this

    // --- what is kept in mind ---------------------------------------------------------------------------------------

    @Test
    fun `a placeholder is told by its file, whatever its link is now, and only for its video`() {
        saw(a)

        assertTrue(named("A", link = "another-link") in placeholders.seen("tt1"))
        assertFalse(b in placeholders.seen("tt1"))
        assertFalse(a in placeholders.seen("tt2"))
    }

    @Test
    fun `how long its clip plays is kept beside it, the latest one seen`() {
        saw(a, clip = 30.seconds)
        saw(a, clip = 45.seconds)

        assertEquals(45.seconds, placeholders.seen("tt1").clipOf(a.from(torrentio)))
        assertNull(placeholders.seen("tt1").clipOf(b.from(torrentio)))
    }

    @Test
    fun `the same file from another add-on is not the placeholder`() {
        saw(a)

        assertFalse(a.from(aio) in placeholders.seen("tt1"))
    }

    @Test
    fun `a release that names no file is told by all there is of it`() {
        val bare = stream("1080p", description = "Dune 1080p")
        val other = stream("720p", description = "Dune 720p")
        saw(bare)

        assertTrue(bare in placeholders.seen("tt1"))
        assertFalse(other in placeholders.seen("tt1"))
    }

    @Test
    fun `one that plays the real film is a placeholder no longer, and the sources follow`() = runTest {
        saw(a)
        saw(b)
        assertTrue(a in placeholders.of("tt1").first())

        placeholders.remove(a.from(torrentio).toChosen("tt1", "Dune", PlaybackPreferences()))

        assertFalse(a in placeholders.of("tt1").first())
        assertTrue(b in placeholders.of("tt1").first())
    }

    // --- Play -------------------------------------------------------------------------------------------------------

    @Test
    fun `Play passes over a placeholder for the next that opens without a download`() = runTest {
        offered(a, b)
        saw(a)

        assertEquals(b, picker.best(ContentType.Movie, "tt1")?.stream)
    }

    @Test
    fun `Play never passes over one to a release a service must download, and with none left it is the first still`() =
        runTest {
            offered(a, download)
            saw(a)

            assertEquals(a, picker.best(ContentType.Movie, "tt1")?.stream)
        }

    @Test
    fun `Play waits for the other add-ons while all that came is placeholders`() = runTest {
        streams.respond(
            "tt1",
            offering(torrentio to listOf(a), pending = listOf(aio)),
            offering(torrentio to listOf(a), aio to listOf(b)),
        )
        saw(a)

        assertEquals(b, picker.best(ContentType.Movie, "tt1")?.stream)
    }

    @Test
    fun `Play's order stands when the placeholder isn't its first`() = runTest {
        offered(download, b, a)
        saw(b)

        assertEquals(a, picker.best(ContentType.Movie, "tt1")?.stream)
        assertEquals(listOf(a, download), listOf(a, b, download).map { it.from(torrentio) }.without(seen()).streams())
    }

    private fun seen() = placeholders.seen("tt1")

    private fun List<Release>.streams() = map { it.stream }

    // --- Resume -----------------------------------------------------------------------------------------------------

    @Test
    fun `Resume doesn't play a remembered release that is a placeholder now, and says why without a name`() = runTest {
        choices.rememberRelease("tt1", playedReleaseOf(a.from(torrentio)))
        offered(a, b)
        saw(a)

        assertTrue(picker.resume(ContentType.Movie, "tt1", "Dune"))

        assertEquals(b, holder.get("tt1")?.stream)
        assertTrue(logger.lines.any { NotResumed.Placeholder.words in it })
        assertTrue(logger.lines.none { "Dune.2021" in it || "cdn.example" in it })
    }

    @Test
    fun `a placeholder still in memory is not handed to the player again`() {
        holder.set(a.from(torrentio).toChosen("tt1", "Dune", PlaybackPreferences()))
        assertTrue(picker.handAgain("tt1"))

        saw(a)

        assertFalse(picker.handAgain("tt1"))
    }

    // --- the player -------------------------------------------------------------------------------------------------

    @Test
    fun `the next episode follows on without its placeholders, in the same release when it is real`() = runTest {
        offered(a, b, c, videoId = "tt5:1:2")
        assertEquals(b, finder.forEpisode(ContentType.Series, "tt5:1:2", "group-B")?.release?.stream)

        saw(b, videoId = "tt5:1:2")
        saw(a, videoId = "tt5:1:2")

        assertEquals(c, finder.forEpisode(ContentType.Series, "tt5:1:2", "group-B")?.release?.stream)
    }

    @Test
    fun `another release after a failure is no placeholder`() = runTest {
        offered(a, b, c)
        saw(b)

        assertEquals(c, finder.alternativeTo(ContentType.Movie, "tt1", a.source)?.stream)
        saw(c)
        assertNull(finder.alternativeTo(ContentType.Movie, "tt1", a.source))
    }

    @Test
    fun `after placeholders the next best is one not tried, not seen, and that no service must fetch`() = runTest {
        offered(a, download, b, c)
        saw(b)

        assertEquals(c, finder.afterPlaceholders(ContentType.Movie, "tt1", listOf(a.source))?.stream)
        assertNull(finder.afterPlaceholders(ContentType.Movie, "tt1", listOf(a.source, c.source)))
    }

    @Test
    fun `the player never steps down to a placeholder`() = runTest {
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1")))
        val heavy = named("H", size = "60 GB")
        offered(heavy, a, named("L", size = "4 GB"))
        val playing = heavy.from(torrentio)
        saw(a)

        val lighter =
            finder.lighterThan(
                ContentType.Movie,
                "tt1",
                PlayingRelease(playing, checkNotNull(playing.bitrateBps)),
                speedBps = 20_000_000,
                heard = null,
            )

        assertEquals("[RD+] L", lighter?.stream?.name)
    }
}
