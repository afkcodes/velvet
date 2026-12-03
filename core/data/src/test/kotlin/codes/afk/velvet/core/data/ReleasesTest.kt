package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.PlayingRelease
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.FakePlayerChoicesStore
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.streamResults
import codes.afk.velvet.core.testing.viewingLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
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
    private val meta = FakeMetaRepository()
    private val finder =
        ReleaseFinder(
            streams,
            viewingLoader(preferences, meta = meta),
            FakePlaybackCapabilities(),
            Dispatchers.Unconfined,
            Placeholders(),
        )

    @Test
    fun `another release is the best one that is not the one that failed`() = runBlocking {
        streams.respond("tt1", streamResults(aio, first, second))

        val next = finder.alternativeTo(ContentType.Movie, "tt1", first.source)

        assertEquals(second.source, next?.stream?.source)
        assertEquals("AIOStreams", next?.addon?.manifest?.name)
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
    fun `what is offered comes as the add-ons answer, in the one ranking, until all have`() = runTest {
        preferences.update { it.copy(playback = it.playback.copy(quality = PreferredQuality.FullHd)) }
        streams.respond("tt1", streamResults(aio, first), streamResults(aio, first, second))

        val offered = finder.offered(ContentType.Movie, "tt1").toList()

        assertEquals(listOf(1, 2), offered.map { it.ranked.size })
        assertEquals(finder.ranked(ContentType.Movie, "tt1"), offered.last().ranked)
        assertEquals(second.source, offered.last().ranked.first().stream.source)
    }

    @Test
    fun `a chosen release carries the languages and where it came from`() = runBlocking {
        streams.respond("tt1", streamResults(aio, first))
        val release = finder.ranked(ContentType.Movie, "tt1").single()

        val chosen = release.toChosen("tt1", "Dune", preferences.preferences.first().playback)

        assertEquals("tt1", chosen.videoId)
        assertEquals("g1", chosen.bingeGroup)
        assertEquals("AIOStreams", chosen.release?.addon?.manifest?.name)
    }

    // --- stepping down -----------------------------------------------------------------------------------------------

    // Torrentio's names for Obsession (109 min): the remux needs 68 Mb/s, the BDRip 14.0, the Spanish BluRay 15.8.
    private val remux =
        stream(
            "[RD+] Torrentio\n4k DV | HDR",
            url = "https://cdn.example.net/remux",
            description = "Obsession.2026.2160p.UHD.BluRay.Remux.DV.P7.HDR.MULTi\n👤 295 💾 55.46 GB ⚙️ TorrentGalaxy",
        )
    private val bdRip =
        stream(
            "[RD+] Torrentio\n1080p DV | HDR",
            url = "https://cdn.example.net/bdrip",
            description =
                "Обсессия / Obsession (2025) UHD BDRip-HEVC 1080p | HDR | Dolby Vision P8 | D P | HDRezka Studio\n" +
                    "👤 17 💾 11.42 GB ⚙️ Rutor\n🇬🇧 / 🇷🇺",
        )
    private val spanish =
        stream(
            "[RD+] Torrentio\n1080p",
            url = "https://cdn.example.net/esp",
            description = "Obsession (2025) [Bluray 1080p][Esp]\n👤 2 💾 12.89 GB ⚙️ Wolfmax4k\n🇪🇸",
        )

    private suspend fun playingRemux(): PlayingRelease {
        meta.respond(
            ContentType.Movie,
            "tt37287335",
            Outcome.Success(metaDetail("tt37287335").copy(runtime = "109 min")),
        )
        streams.respond("tt37287335", streamResults(aio, remux, spanish, bdRip))
        val playing = finder.ranked(ContentType.Movie, "tt37287335").first { it.stream == remux }
        return PlayingRelease(playing, checkNotNull(playing.bitrateBps))
    }

    @Test
    fun `a lighter release is asked of the add-ons again and chosen for the speed measured now`() = runBlocking {
        val playing = playingRemux()

        val lighter = finder.lighterThan(ContentType.Movie, "tt37287335", playing, speedBps = 25_000_000, heard = "eng")

        assertEquals(bdRip.source, lighter?.stream?.source)
    }

    @Test
    fun `the language heard is kept as the track names it`() = runBlocking {
        val playing = playingRemux()

        val lighter = finder.lighterThan(ContentType.Movie, "tt37287335", playing, speedBps = 25_000_000, heard = "spa")

        assertEquals(spanish.source, lighter?.stream?.source)
    }

    @Test
    fun `with nobody answering there is nothing to step down to`() = runBlocking {
        val playing = playingRemux()
        streams.respond("tt37287335")

        assertNull(finder.lighterThan(ContentType.Movie, "tt37287335", playing, speedBps = 25_000_000, heard = null))
    }

    // --- file sizes and kept choices -----------------------------------------------------------------------------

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
