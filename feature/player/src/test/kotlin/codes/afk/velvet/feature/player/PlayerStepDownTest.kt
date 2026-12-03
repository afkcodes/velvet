package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.playedReleaseOf
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.playback.AudioTrackOption
import codes.afk.velvet.core.playback.NetworkDiagnostics
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.streamResults
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stepping down before a stall, as the viewer sees it: switched by itself at the same second with a notice, offered as
 * a pill that switches, or never, as Settings says. Torrentio's names for Obsession (109 min); the links are invented.
 */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher, advanceTimeBy, runCurrent
internal class PlayerStepDownTest : PlayerViewModelTestBase() {
    private val torrentio = addon("Torrentio")
    private val runtime = 109.minutes
    private val at = 40.minutes.inWholeMilliseconds

    private fun torrentio(name: String, description: String, link: String): Stream =
        stream("[RD+] Torrentio\n$name", url = "https://cdn.example.net/secret/$link", description = description)

    // 55.46 GB: 68 Mb/s.
    private val remux =
        torrentio(
            "4k DV | HDR",
            "Obsession.2026.2160p.UHD.BluRay.Remux.DV.P7.HDR.MULTi[Ben The Men].mkv\n" +
                "👤 295 💾 55.46 GB ⚙️ TorrentGalaxy\nMulti Audio / 🇬🇧",
            "remux.mkv",
        )
    // 11.53 GB: 14.1 Mb/s.
    private val web =
        torrentio("4k DV", "Obsession.2025.DV.2160p.WEB.h265-TRB\n👤 12 💾 11.53 GB ⚙️ TorrentGalaxy", "web.mkv")
    // 11.42 GB: 14.0 Mb/s.
    private val bdRip =
        torrentio(
            "1080p DV | HDR",
            "Обсессия / Obsession (2025) UHD BDRip-HEVC 1080p | HDR | Dolby Vision P8 | D P | HDRezka Studio\n" +
                "👤 17 💾 11.42 GB ⚙️ Rutor\n🇬🇧 / 🇷🇺",
            "bdrip.mkv",
        )
    // 998.63 MB: 1.22 Mb/s.
    private val hd = torrentio("720p", "Obsession 2025 720p BluRay\n👤 266 💾 998.63 MB ⚙️ YTS", "hd.mp4")
    // 363.16 MB: 0.44 Mb/s.
    private val sd = torrentio("480p", "Obsession 2026 WEB-DL English 480p 350MB\n👤 1 💾 363.16 MB ⚙️ EXT", "sd.mkv")

    private var second = 0

    private fun playing(stream: Stream, vararg offered: Stream) {
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1").copy(runtime = "109 min")))
        streams.respond("tt1", streamResults(torrentio, stream, *offered))
        holder.set(
            ChosenStream(
                videoId = "tt1",
                title = "Obsession",
                stream = stream,
                subtitles = emptyList(),
                preferredAudioLanguages = listOf("eng", "en"),
                preferredSubtitleLanguages = emptyList(),
                release = releaseOf(torrentio, 0, stream, null, runtime),
            )
        )
    }

    private suspend fun mode(mode: StepDownMode) = preferences.updatePlayback { it.copy(stepDown = mode) }

    /** The player's ViewModel, with its state watched as the screen watches it. */
    private fun TestScope.player(): PlayerViewModel =
        viewModel().also { model ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect {} }
        }

    /** The film plays [at] in English, and the first frame has been shown. */
    private fun filmPlays() {
        val english = AudioTrackOption(TrackId(1, 0), "English · TrueHD 7.1", "eng", false, true, isSelected = true)
        controller.report(PlayerState(PlaybackStatus.Playing, runtime.inWholeMilliseconds, listOf(english)))
        controller.positionMs = at
    }

    /** One second of the film playing with [bufferedMs] ahead, as the engine's diagnostics tell it. */
    private fun second(bufferedMs: Long) {
        second++
        clock.advanceBy(1.seconds)
        controller.positionMs += 1_000
        controller.report(
            PlaybackDiagnostics(
                network =
                    NetworkDiagnostics(downloadedBytes = second * 1_000L, bufferedMs = bufferedMs, startupMs = 1_200)
            )
        )
    }

    /** Fifteen seconds settle the start; then [mbps] is all the connection gives while the buffer drains under 20 s. */
    private suspend fun connectionFallsBehind(mbps: Double) {
        repeat(16) { second(bufferedMs = 60_000) }
        controller.speedSamples.emit((mbps * 1_000_000).toLong())
        second(bufferedMs = 8_000)
    }

    @Test
    fun `switching automatically, the lighter release plays at the same second and a notice says so`() = runPlayerTest {
        playing(remux, web)
        val model = player()
        filmPlays()

        connectionFallsBehind(mbps = 25.0)

        assertEquals(2, controller.prepared.size)
        assertEquals("https://cdn.example.net/secret/web.mkv", controller.prepared.last().url)
        assertEquals(controller.positionMs, controller.prepared.last().startPositionMs)
        assertEquals(StepDownUi("4K", sameHeight = true, offered = false), model.state.value.stepDown)
        assertEquals(remux, holder.get("tt1")?.stream)
    }

    @Test
    fun `a step down leaves the remembered release the one chosen, so the next Resume plays the remux again`() =
        runPlayerTest {
            playing(remux, web)
            player()
            filmPlays()
            connectionFallsBehind(mbps = 25.0)
            assertEquals(remux, holder.get("tt1")?.stream)

            filmPlays()
            advanceTimeBy(SAVE_EVERY_MILLIS + 1)

            assertEquals(
                playedReleaseOf(releaseOf(torrentio, 0, remux, null, runtime)),
                choices.choices.first().releases["tt1"],
            )
        }

    @Test
    fun `after a step down a Resume in the same session opens the release chosen, and it stays the one kept`() =
        runPlayerTest {
            playing(remux, web)
            player()
            filmPlays()
            connectionFallsBehind(mbps = 25.0)
            assertEquals("https://cdn.example.net/secret/web.mkv", controller.prepared.last().url)

            // Home's Resume opens a new player on whatever the holder has for the film.
            viewModel(request.copy(resume = true))
            filmPlays()
            advanceTimeBy(SAVE_EVERY_MILLIS + 1)

            assertEquals("https://cdn.example.net/secret/remux.mkv", controller.prepared.last().url)
            assertEquals(
                playedReleaseOf(releaseOf(torrentio, 0, remux, null, runtime)),
                choices.choices.first().releases["tt1"],
            )
        }

    @Test
    fun `stepping to another height, the notice names it`() = runPlayerTest {
        playing(remux, bdRip)
        val model = player()
        filmPlays()

        connectionFallsBehind(mbps = 25.0)

        assertEquals(StepDownUi("1080p", sameHeight = false, offered = false), model.state.value.stepDown)
        assertEquals("https://cdn.example.net/secret/bdrip.mkv", controller.prepared.last().url)
    }

    @Test
    fun `the notice goes once it has been seen while the film plays`() = runPlayerTest {
        playing(remux, web)
        val model = player()
        filmPlays()
        connectionFallsBehind(mbps = 25.0)

        filmPlays()
        advanceTimeBy(CONTROLS_HIDE_MILLIS + NOTICE_MILLIS + 1)

        assertNull(model.state.value.stepDown)
    }

    @Test
    fun `the step is in the stats and in the log, which never has a link`() = runPlayerTest {
        playing(remux, web)
        val model = player()
        filmPlays()
        connectionFallsBehind(mbps = 25.0)

        model.controls.onToggleStats()
        second(bufferedMs = 8_000)

        // The height stays, so the bitrates say what changed: the remux's 68 Mb/s, the WEB's 14.
        val network = model.state.value.stats.orEmpty().section("Network")
        assertEquals("2160p, 68 → 14 Mb/s (connection)", network["Stepped down"])
        assertTrue(logger.lines.any { it.contains("Stepped down: 2160p, 68 → 14 Mb/s (connection)") })
        assertFalse(logger.lines.any { it.contains("https://") || it.contains("secret") })
    }

    @Test
    fun `a step to another height is said by its heights, one of the same height by its bitrates`() {
        val across = SteppedDown(2160, 1080, StepDownCause.Connection, fromBps = 67_800_000, toBps = 14_000_000)
        val same = SteppedDown(1080, 1080, StepDownCause.Stalls, fromBps = 3_450_000, toBps = 2_600_000)

        assertEquals("2160p → 1080p (connection)", stepWords(across))
        assertEquals("1080p, 3.5 → 2.6 Mb/s (stalls)", stepWords(same))
    }

    @Test
    fun `asked, the pill offers the lighter release and taking it plays it from where the film is`() = runPlayerTest {
        mode(StepDownMode.Ask)
        playing(remux, web)
        val model = player()
        filmPlays()

        connectionFallsBehind(mbps = 25.0)

        assertEquals(StepDownUi("4K", sameHeight = true, offered = true), model.state.value.stepDown)
        assertEquals(1, controller.prepared.size)

        second(bufferedMs = 7_000)
        model.moments.onStepDown()
        runCurrent()

        assertEquals(2, controller.prepared.size)
        assertEquals("https://cdn.example.net/secret/web.mkv", controller.prepared.last().url)
        assertEquals(controller.positionMs, controller.prepared.last().startPositionMs)
        assertNull(model.state.value.stepDown)
    }

    @Test
    fun `never, nothing is asked of the add-ons and nothing changes`() = runPlayerTest {
        mode(StepDownMode.Never)
        playing(remux, web)
        val model = player()
        filmPlays()

        connectionFallsBehind(mbps = 25.0)

        assertEquals(1, controller.prepared.size)
        assertTrue(streams.requests.isEmpty())
        assertNull(model.state.value.stepDown)
    }

    @Test
    fun `an HLS stream adapts by itself, so it is never stepped down`() = runPlayerTest {
        val hls = stream("[RD+] Torrentio\n4k DV | HDR", url = "https://cdn.example.net/secret/master.m3u8?t=1")
        playing(hls.copy(description = remux.description), web)
        val model = player()
        filmPlays()

        connectionFallsBehind(mbps = 25.0)

        assertTrue(streams.requests.isEmpty())
        assertNull(model.state.value.stepDown)
    }

    @Test
    fun `a live stream, with no length, is never stepped down`() = runPlayerTest {
        playing(remux, web)
        val model = player()
        filmPlays()
        controller.report(controller.playerState.copy(durationMs = null))

        connectionFallsBehind(mbps = 25.0)

        assertTrue(streams.requests.isEmpty())
        assertNull(model.state.value.stepDown)
    }

    @Test
    fun `switching automatically, a step below 720p is asked first`() = runPlayerTest {
        playing(hd, sd)
        val model = player()
        filmPlays()

        connectionFallsBehind(mbps = 0.8)

        assertEquals(StepDownUi("480p", sameHeight = false, offered = true), model.state.value.stepDown)
        assertEquals(1, controller.prepared.size)
    }

    @Test
    fun `with nothing lighter offered nothing happens`() = runPlayerTest {
        playing(web, remux)
        val model = player()
        filmPlays()

        connectionFallsBehind(mbps = 5.0)

        assertEquals(1, streams.requests.size)
        assertEquals(1, controller.prepared.size)
        assertNull(model.state.value.stepDown)
    }
}
