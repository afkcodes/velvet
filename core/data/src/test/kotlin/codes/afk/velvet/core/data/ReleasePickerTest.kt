package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.ConnectionSpeed
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.DolbyVisionPlayback
import codes.afk.velvet.core.model.DolbyVisionProfile
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.Transport
import codes.afk.velvet.core.model.VideoCodec
import codes.afk.velvet.core.testing.FakeConnectionSpeedRepository
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.FakePlayerChoicesRepository
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.FakeSubtitleRepository
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.startLookups
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.subtitle
import codes.afk.velvet.core.testing.viewingLoader
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** What every Play button starts: the first ranked release, as soon as one is there. */
class ReleasePickerTest {
    private val streams = FakeStreamRepository()
    private val preferences = FakePreferencesRepository()
    private val holder = ChosenStreamHolder()
    private val choices = FakePlayerChoicesRepository()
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
            FakeLogger(),
            Placeholders(),
        )
    private val aio = addon("AIOStreams", isAiostreams = true)
    private val torrentio = addon("Torrentio")

    private val ready4k = stream("[TB+] AIOStreams 4K", url = "https://cdn.example.net/a.mkv")
    private val ready1080 = stream("[TB+] AIOStreams 1080p", url = "https://cdn.example.net/b.mkv")
    private val slow = stream("[RD download] Torrentio 4K", url = "https://cdn.example.net/c.mkv")

    private fun snapshot(vararg answers: AddonResponse<List<Stream>>, pending: List<Addon> = emptyList()) =
        StreamResults(AddonResponses(answers.toList(), pending), SearchDetails.NotConfigured)

    private fun ok(addon: Addon, vararg found: Stream) = AddonResponse(addon, Outcome.Success(found.toList()))

    @Test
    fun `the best is the first ranked release, ready ones before the rest`() = runTest {
        streams.respond("tt1", snapshot(ok(torrentio, slow), ok(aio, ready4k, ready1080)))

        assertSame(ready4k, picker.best(ContentType.Movie, "tt1")?.stream)
    }

    @Test
    fun `the preferred quality decides among releases that are equally ready`() = runTest {
        preferences.update { it.copy(playback = PlaybackPreferences(quality = PreferredQuality.FullHd)) }
        streams.respond("tt1", snapshot(ok(aio, ready4k, ready1080)))

        assertSame(ready1080, picker.best(ContentType.Movie, "tt1")?.stream)
    }

    // A phone whose Dolby Vision decoder takes 5 and 8 but not 7 (the POCO F4), and one that cannot decode AV1.
    private fun pickerOn(device: FakePlaybackCapabilities) =
        ReleasePicker(
            streams,
            preferences,
            holder,
            device,
            viewingLoader(preferences),
            Dispatchers.Unconfined,
            startLookups(),
            TimeSource.Monotonic,
            choices,
            FakeLogger(),
            Placeholders(),
        )

    private val phone =
        FakePlaybackCapabilities(dolbyVision = mapOf(DolbyVisionProfile.Profile7 to DolbyVisionPlayback.BaseLayer))
    private val remux =
        stream(
            "[TB+] Dune.2021.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC.TrueHD.Atmos-GRP",
            url = "https://cdn.example.net/r.mkv",
        )
    private val webDl =
        stream("[TB+] Dune.2021.2160p.WEB-DL.DDP5.1.Atmos.DV.HDR10.H.265-FLUX", url = "https://cdn.example.net/w.mkv")

    @Test
    fun `a phone that cannot decode Dolby Vision 7 picks the 8_1 release of the same title`() = runTest {
        streams.respond("tt1", snapshot(ok(aio, remux, webDl)))

        assertSame(webDl, pickerOn(phone).best(ContentType.Movie, "tt1")?.stream)
    }

    @Test
    fun `a device that plays Dolby Vision 7 keeps the add-ons' order`() = runTest {
        streams.respond("tt1", snapshot(ok(aio, remux, webDl)))

        assertSame(remux, pickerOn(FakePlaybackCapabilities()).best(ContentType.Movie, "tt1")?.stream)
    }

    @Test
    fun `when nothing plays here one is still picked, the add-ons' first`() = runTest {
        val noHevc =
            FakePlaybackCapabilities(maxHeight = mapOf(VideoCodec.Hevc to 0), screen = DynamicRange.entries.toSet())
        streams.respond("tt1", snapshot(ok(aio, remux, webDl)))

        assertSame(remux, pickerOn(noHevc).best(ContentType.Movie, "tt1")?.stream)
    }

    @Test
    fun `on a connection that can't carry the remux Play picks the release it can, from the title's runtime`() =
        runTest {
            val meta = FakeMetaRepository().apply { respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail())) }
            val speeds = FakeConnectionSpeedRepository(ConnectionSpeed(Transport.Wifi, 25_000_000))
            val viewings = viewingLoader(preferences, speeds, meta)
            val picker =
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
                    FakeLogger(),
                    Placeholders(),
                )
            // Over the title's 120 minutes: 60 GB is about 67 Mb/s, 12 GB about 13.
            val bigRemux = remux.copy(hints = remux.hints.copy(videoSize = 60_000_000_000))
            val smallWeb = webDl.copy(hints = webDl.hints.copy(videoSize = 12_000_000_000))
            streams.respond("tt1", snapshot(ok(aio, bigRemux, smallWeb)))

            assertSame(smallWeb, picker.best(ContentType.Movie, "tt1")?.stream)

            speeds.speed.value = null
            assertSame(bigRemux, picker.best(ContentType.Movie, "tt1")?.stream)
        }

    @Test
    fun `when the connection makes Play choose, a show watched in Hindi keeps to a Hindi release`() = runTest {
        val meta = FakeMetaRepository().apply { respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail())) }
        val speeds = FakeConnectionSpeedRepository(ConnectionSpeed(Transport.Wifi, 25_000_000))
        val choices = FakePlayerChoicesRepository()
        val picker =
            ReleasePicker(
                streams,
                preferences,
                holder,
                FakePlaybackCapabilities(),
                viewingLoader(preferences, speeds, meta, choices),
                Dispatchers.Unconfined,
                startLookups(),
                TimeSource.Monotonic,
                choices,
                FakeLogger(),
                Placeholders(),
            )
        preferences.update { it.copy(playback = PlaybackPreferences(audioLanguage = "en")) }
        val bigRemux = remux.copy(hints = remux.hints.copy(videoSize = 60_000_000_000))
        val english =
            stream("[TB+] Dune.2021.2160p.WEB-DL.English.DDP5.1.DV.HDR10.H.265", url = "https://cdn.example.net/e.mkv")
                .let { it.copy(hints = it.hints.copy(videoSize = 12_000_000_000)) }
        val hindi =
            stream("[TB+] Dune.2021.2160p.WEB-DL.Hindi.DDP5.1.DV.HDR10.H.265", url = "https://cdn.example.net/h.mkv")
                .let { it.copy(hints = it.hints.copy(videoSize = 12_000_000_000)) }
        streams.respond("tt1", snapshot(ok(aio, bigRemux, english, hindi)))

        assertSame(english, picker.best(ContentType.Movie, "tt1")?.stream)

        choices.setAudioLanguage("tt1", "hin")
        assertSame(hindi, picker.best(ContentType.Movie, "tt1")?.stream)
    }

    @Test
    fun `a show watched in Hindi starts with a Hindi release, and one watched in Settings' own language as before`() =
        runTest {
            val choices = FakePlayerChoicesRepository()
            val picker =
                ReleasePicker(
                    streams,
                    preferences,
                    holder,
                    FakePlaybackCapabilities(),
                    viewingLoader(preferences, choices = choices),
                    Dispatchers.Unconfined,
                    startLookups(),
                    TimeSource.Monotonic,
                    choices,
                    FakeLogger(),
                    Placeholders(),
                )
            preferences.update { it.copy(playback = PlaybackPreferences(audioLanguage = "en")) }
            val english = stream("[TB+] Show.S01E02.1080p.WEB-DL.English", url = "https://cdn.example.net/e.mkv")
            val hindi = stream("[TB+] Show.S01E02.1080p.WEB-DL.Hindi", url = "https://cdn.example.net/h.mkv")
            streams.respond("tt5:1:2", snapshot(ok(aio, ready4k, english, hindi)))

            choices.setAudioLanguage("tt5", "hin")
            assertSame(hindi, picker.best(ContentType.Series, "tt5:1:2")?.stream)

            // English is Settings' own: the few releases that say so are not lifted over the 4K that doesn't.
            choices.setAudioLanguage("tt5", "eng")
            assertSame(ready4k, picker.best(ContentType.Series, "tt5:1:2")?.stream)
        }

    @Test
    fun `it does not wait for slower add-ons once one release is there`() = runTest {
        // Torrentio never answers: the first release is what Play starts all the same.
        streams.respond(
            "tt1",
            flow {
                emit(snapshot(ok(aio, ready4k), pending = listOf(torrentio)))
                awaitCancellation()
            },
        )

        assertSame(ready4k, picker.best(ContentType.Movie, "tt1")?.stream)
    }

    @Test
    fun `nothing playable once everyone has answered, or nobody to ask, is no release`() = runTest {
        streams.respond("tt1", snapshot(ok(aio), AddonResponse(torrentio, Outcome.Failure(DomainError.Timeout))))

        assertNull(picker.best(ContentType.Movie, "tt1"))
        assertNull(picker.best(ContentType.Movie, "tt-unknown"))
    }

    @Test
    fun `starting hands the release to the player with its subtitles and the viewer's languages`() = runTest {
        preferences.update { it.copy(playback = PlaybackPreferences(audioLanguage = "ja", subtitleLanguage = "en")) }
        val own = subtitle("eng")
        val subtitled = ready4k.copy(subtitles = listOf(own))
        streams.respond("tt5:2:3", snapshot(ok(aio, subtitled)))

        assertTrue(picker.start(ContentType.Series, "tt5:2:3", "Severance"))

        val chosen = checkNotNull(holder.get("tt5:2:3"))
        assertSame(subtitled, chosen.stream)
        assertEquals("Severance", chosen.title)
        assertEquals(listOf(own), chosen.subtitles)
        assertEquals(listOf("jpn", "ja"), chosen.preferredAudioLanguages)
        assertEquals(listOf("eng", "en"), chosen.preferredSubtitleLanguages)
    }

    @Test
    fun `with nothing to start the player is handed nothing`() = runTest {
        streams.respond("tt1", snapshot(ok(aio)))

        assertFalse(picker.start(ContentType.Movie, "tt1", "Dune"))
        assertNull(holder.get("tt1"))
    }

    private val time = TestTimeSource()
    private val asked = FakeSubtitleRepository()

    private fun timedPicker() =
        ReleasePicker(
            streams,
            preferences,
            holder,
            FakePlaybackCapabilities(),
            viewingLoader(preferences),
            Dispatchers.Unconfined,
            startLookups(asked),
            time,
            choices,
            FakeLogger(),
            Placeholders(),
        )

    @Test
    fun `handing a release over marks when it was asked for and chosen, and asks for its subtitles at once`() =
        runTest {
            val named = ready4k.copy(hints = ready4k.hints.copy(filename = "Dune.2021.mkv"))
            val release = releaseOf(aio, 0, named, null)
            val tapped = time.markNow()
            time += 300.milliseconds

            timedPicker().hand(ContentType.Movie, "tt1", "Dune", release, tapped)

            assertEquals(300L, holder.get("tt1")?.marks?.choosingMs)
            assertEquals(listOf("tt1"), asked.requests)
            assertEquals(mapOf("filename" to "Dune.2021.mkv"), asked.extras.single())
        }

    @Test
    fun `starting the release held in memory again marks it asked for now`() = runTest {
        val picker = timedPicker()
        picker.hand(ContentType.Movie, "tt1", "Dune", releaseOf(aio, 0, ready4k, null), time.markNow() - 5.seconds)

        assertTrue(picker.handAgain("tt1"))

        assertEquals(0L, holder.get("tt1")?.marks?.choosingMs)
        assertFalse(picker.handAgain("tt2"))
    }
}
