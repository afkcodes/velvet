package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.testing.FakePlayerChoicesStore
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.searchResult
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.streamResults
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleasesTest {
    private val streams = FakeStreamRepository()
    private val preferences = FakePreferencesRepository()
    private val aio = addon("AIOStreams")
    private val first = stream("Show 2160p", url = "https://cdn.example.net/a", bingeGroup = "g1")
    private val second = stream("Show 1080p", url = "https://cdn.example.net/b", bingeGroup = "g2")
    private val finder = ReleaseFinder(streams, AddonOrderRanking(), preferences)

    @Test
    fun `another release is the best one that is not the one that failed`() = runBlocking {
        streams.respond("tt1", streamResults(aio, first, second))

        val next = finder.alternativeTo(ContentType.Movie, "tt1", first.source)

        assertEquals(second.source, next?.stream?.source)
        assertEquals("AIOStreams", next?.origin?.addonName)
    }

    @Test
    fun `with one release only there is no other`() = runBlocking {
        streams.respond("tt1", streamResults(aio, first))

        assertNull(finder.alternativeTo(ContentType.Movie, "tt1", first.source))
    }

    @Test
    fun `an episode follows on in the same release when it is offered, else the best`() = runBlocking {
        streams.respond("tt5:1:2", streamResults(aio, first, second))

        val same = finder.forEpisode(ContentType.Series, "tt5:1:2", "g2")
        val best = finder.forEpisode(ContentType.Series, "tt5:1:2", "gone")

        assertEquals(second.source, same?.release?.stream?.source)
        assertTrue(same!!.sameRelease)
        assertEquals(first.source, best?.release?.stream?.source)
        assertEquals(false, best?.sameRelease)
    }

    @Test
    fun `releases that are not links the player can open are left out`() = runBlocking {
        val torrent = first.copy(source = StreamSource.Torrent("abc", null, emptyList()))
        streams.respond("tt1", streamResults(aio, torrent))

        assertTrue(finder.ranked(ContentType.Movie, "tt1").isEmpty())
    }

    @Test
    fun `the viewer's preferred quality is moved to the front`() = runBlocking {
        preferences.update { it.copy(playback = it.playback.copy(quality = PreferredQuality.FullHd)) }
        streams.respond("tt1", streamResults(aio, first, second))

        assertEquals(second.source, finder.ranked(ContentType.Movie, "tt1").first().stream.source)
    }

    @Test
    fun `the search details name the service and travel with the release`() = runBlocking {
        val details = searchResult().copy(source = first.source, service = "torbox", bingeGroup = "g1")
        val results = streamResults(addon("AIOStreams", isAiostreams = true), first)
        streams.respond("tt1", results.copy(details = SearchDetails.Loaded(listOf(details))))

        val release = finder.ranked(ContentType.Movie, "tt1").single()

        assertEquals("torbox", release.origin.details?.service)
    }

    @Test
    fun `slow add-ons are not waited for beyond the limit, what has answered is used`() = runTest {
        streams.respond(
            "tt1",
            flow {
                emit(streamResults(aio, first))
                kotlinx.coroutines.awaitCancellation()
            },
        )

        assertEquals(1, finder.ranked(ContentType.Movie, "tt1").size)
    }

    @Test
    fun `a chosen release carries the languages and where it came from`() = runBlocking {
        streams.respond("tt1", streamResults(aio, first))
        val release = finder.ranked(ContentType.Movie, "tt1").single()

        val chosen = release.toChosen("tt1", "Dune", preferences.preferences.first().playback)

        assertEquals("tt1", chosen.videoId)
        assertEquals("g1", chosen.bingeGroup)
        assertEquals("AIOStreams", chosen.origin?.addonName)
    }

    // --- file sizes and kept choices -----------------------------------------------------------------------------

    @Test
    fun `sizes read in gigabytes from one gigabyte up and megabytes below`() {
        assertEquals(FileSize("14.2", "GB"), fileSizeOf(14_200_000_000))
        assertEquals(FileSize("372", "MB"), fileSizeOf(372_000_000))
        assertNull(fileSizeOf(null))
        assertNull(fileSizeOf(0))
    }

    @Test
    fun `choices are kept per title with the oldest forgotten first`() = runBlocking {
        val repository = DefaultPlayerChoicesRepository(FakePlayerChoicesStore())

        repository.setFit("tt0", PictureFit.Fill)
        repeat(MAX_REMEMBERED_TITLES) { repository.setSubtitleDelay("t$it", 10) }
        repository.setAudioDelay(-30)

        val kept: PlayerChoices = repository.choices.first()
        assertEquals(MAX_REMEMBERED_TITLES, kept.titles.size)
        assertNull(kept.titles["tt0"])
        assertEquals(10, kept.titles.getValue("t5").subtitleDelayMs)
        assertEquals(-30, kept.audioDelayMs)
    }

    @Test
    fun `a title keeps its fit and its delay apart`() = runBlocking {
        val repository = DefaultPlayerChoicesRepository(FakePlayerChoicesStore())

        repository.setFit("tt1", PictureFit.Crop239)
        repository.setSubtitleDelay("tt1", 120)

        val title = repository.choices.first().titles.getValue("tt1")
        assertEquals(PictureFit.Crop239, title.fit)
        assertEquals(120, title.subtitleDelayMs)
    }
}
