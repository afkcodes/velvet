package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.playback.AudioTrackOption
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.playback.ReleaseIdentity
import codes.afk.velvet.core.playback.SubtitleTrackOption
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.streamResults
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** An expired or revoked link is mended by itself: quietly again, then asked of the add-ons again, then the failure. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher, advanceTimeBy
internal class PlayerLinkRecoveryTest : MomentsTestBase() {
    private val refused = PlaybackStatus.Error(PlaybackError.SourceUnavailable(403))
    private val at = 18.minutes.inWholeMilliseconds
    private val oldLink = "https://cdn.example.net/secret/old.mkv"
    private val freshLink = "https://cdn.example.net/secret/fresh.mkv"

    private fun dune(url: String): Stream =
        stream(
            "Dune 2160p",
            url = url,
            bingeGroup = "dune-group",
            filename = "Dune.2021.2160p.mkv",
            videoSize = 61_234_567_890,
        )

    private fun chooseDune() {
        val chosen = dune(oldLink)
        holder.set(
            ChosenStream(
                videoId = "tt1",
                title = "Dune",
                stream = chosen,
                subtitles = emptyList(),
                preferredAudioLanguages = listOf("eng"),
                preferredSubtitleLanguages = listOf("eng"),
                release = releaseOf(streamsAddon, 0, chosen, null),
            )
        )
    }

    private fun tracks(frenchPlays: Boolean, subtitlesShow: Boolean, status: PlaybackStatus = PlaybackStatus.Playing) =
        PlayerState(
            status = status,
            durationMs = 2 * 60 * 60_000L,
            audioTracks =
                listOf(
                    AudioTrackOption(TrackId(1, 0), "English · DD+ 5.1", "eng", false, false, !frenchPlays),
                    AudioTrackOption(TrackId(1, 1), "French · AC-3 5.1", "fra", false, false, frenchPlays),
                ),
            subtitleTracks = listOf(SubtitleTrackOption(TrackId(2, 0), "English", "eng", false, false, subtitlesShow)),
        )

    private fun watching() {
        controller.report(tracks(frenchPlays = true, subtitlesShow = false))
        controller.report(PlaybackProgress(at, at, 2 * 60 * 60_000L))
    }

    @Test
    fun `a refused link is first tried again quietly at the same second`() = runPlayerTest {
        chooseDune()
        val seen = mutableListOf<PlayerUiState>()
        val model = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect { seen += it } }
        watching()

        controller.report(refused)

        assertEquals(2, controller.prepared.size)
        assertEquals(oldLink, controller.prepared.last().url)
        assertEquals(at, controller.prepared.last().startPositionMs)
        assertTrue(streams.requests.isEmpty())
        assertTrue(seen.none { it.playback is PlaybackUi.Failed || it.failure != null })
        assertTrue(model.state.value.playback is PlaybackUi.Buffering)
    }

    @Test
    fun `the viewer's audio and subtitles, and where they were, survive the retry`() = runPlayerTest {
        chooseDune()
        viewModel()
        watching()
        controller.report(tracks(frenchPlays = true, subtitlesShow = true))

        controller.report(refused)
        // The reopened file plays with the defaults first.
        controller.report(tracks(frenchPlays = false, subtitlesShow = false))

        assertTrue(controller.commands.contains("selectAudioTrack(1, 1)"))
        assertTrue(controller.commands.contains("selectSubtitleTrack(2, 0)"))
        assertEquals(at, controller.prepared.last().startPositionMs)
    }

    @Test
    fun `subtitles the viewer had switched off stay off`() = runPlayerTest {
        chooseDune()
        viewModel()
        watching()

        controller.report(refused)
        controller.report(tracks(frenchPlays = true, subtitlesShow = true))

        assertTrue(controller.commands.contains("selectSubtitleTrack(null)"))
        assertFalse(controller.commands.any { it.startsWith("selectAudioTrack") })
    }

    @Test
    fun `when the retry is refused too, the add-ons are asked again and the same release plays at the same second`() =
        runPlayerTest {
            chooseDune()
            streams.respond(
                "tt1",
                streamResults(streamsAddon, stream("Other", bingeGroup = "z", filename = "Z.mkv"), dune(freshLink)),
            )
            val seen = mutableListOf<PlayerUiState>()
            val model = viewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect { seen += it } }
            watching()

            controller.report(refused)
            controller.report(refused)

            assertEquals(3, controller.prepared.size)
            assertEquals(freshLink, controller.prepared.last().url)
            assertEquals(at, controller.prepared.last().startPositionMs)
            assertEquals(1, streams.requests.size)
            assertEquals(
                freshLink,
                (holder.get("tt1")?.stream?.source as? codes.afk.velvet.core.model.StreamSource.Url)?.url,
            )
            assertTrue(seen.none { it.failure != null })
        }

    @Test
    fun `the fresh link names the same release as the expired one, so what the storage buffer holds is read again`() =
        runPlayerTest {
            chooseDune()
            streams.respond("tt1", streamResults(streamsAddon, dune(freshLink)))
            viewModel()
            watching()

            controller.report(refused)
            controller.report(refused)

            val expired = controller.prepared.first()
            val fresh = controller.prepared.last()
            assertEquals(freshLink, fresh.url)
            assertEquals(ReleaseIdentity(streamsAddon.key.value, "Dune.2021.2160p.mkv", 61_234_567_890), fresh.release)
            assertEquals(expired.release, fresh.release)
        }

    @Test
    fun `the release that is played from its fresh link keeps the viewer's tracks`() = runPlayerTest {
        chooseDune()
        streams.respond("tt1", streamResults(streamsAddon, dune(freshLink)))
        viewModel()
        watching()

        controller.report(refused)
        controller.report(refused)
        controller.report(tracks(frenchPlays = false, subtitlesShow = false))

        assertEquals(1, controller.commands.count { it == "selectAudioTrack(1, 1)" })
    }

    @Test
    fun `with no matching release the failure screen takes over`() = runPlayerTest {
        chooseDune()
        streams.respond("tt1", streamResults(streamsAddon, stream("Other", bingeGroup = "z", filename = "Z.mkv")))
        val model = viewModel()
        model.state.observe {
            watching()

            controller.report(refused)
            controller.report(refused)

            assertEquals(2, controller.prepared.size)
            val state = expectMostRecentItem()
            assertEquals(PlaybackUi.Failed(FailureKind.LinkExpired), state.playback)
        }
    }

    @Test
    fun `when the fresh link is refused too the failure screen takes over, and nothing is tried a third time`() =
        runPlayerTest {
            chooseDune()
            streams.respond("tt1", streamResults(streamsAddon, dune(freshLink)))
            val model = viewModel()
            model.state.observe {
                watching()

                controller.report(refused)
                controller.report(refused)
                controller.report(refused)

                assertEquals(3, controller.prepared.size)
                assertEquals(PlaybackUi.Failed(FailureKind.LinkExpired), expectMostRecentItem().playback)
            }
        }

    @Test
    fun `trying again from the failure screen does not start another round`() = runPlayerTest {
        chooseDune()
        val model = viewModel()
        model.state.observe {
            watching()
            refuseLinkForGood()
            expectMostRecentItem()

            model.transport.onRetry()
            controller.report(refused)

            assertEquals(2, controller.prepared.size)
            assertEquals(PlaybackUi.Failed(FailureKind.LinkExpired), expectMostRecentItem().playback)
        }
    }

    @Test
    fun `a link that played for a while gets its two tries again when it expires later`() = runPlayerTest {
        chooseDune()
        viewModel()
        watching()
        controller.report(refused)
        controller.report(PlaybackStatus.Playing)
        advanceTimeBy(6_000)

        controller.report(refused)

        assertEquals(3, controller.prepared.size)
        assertEquals(oldLink, controller.prepared.last().url)
        assertTrue(streams.requests.isEmpty())
    }

    @Test
    fun `a link that fails again at once is not mended in a loop`() = runPlayerTest {
        chooseDune()
        viewModel()
        watching()

        repeat(6) {
            controller.report(refused)
            controller.report(PlaybackStatus.Playing)
            advanceTimeBy(1_000)
        }

        // One quiet retry; the re-fetch found nothing; then only the failure screen.
        assertEquals(2, controller.prepared.size)
    }

    @Test
    fun `other errors are left to the failure screen`() = runPlayerTest {
        for (error in
            listOf(
                PlaybackError.Network,
                PlaybackError.DecoderFailure,
                PlaybackError.UnsupportedFormat,
                PlaybackError.CorruptMedia,
                PlaybackError.Unknown,
            )) {
            chooseDune()
            val model = viewModel()
            model.state.observe {
                watching()
                val before = controller.prepared.size

                controller.report(PlaybackStatus.Error(error))

                assertEquals(before, controller.prepared.size)
                assertTrue(expectMostRecentItem().playback is PlaybackUi.Failed)
            }
        }
    }

    @Test
    fun `the position is kept and nothing is marked watched while the link is mended`() = runPlayerTest {
        chooseDune()
        val model = viewModel()
        model.state.observe {
            watching()
            controller.report(PlaybackStatus.Playing)
            expectMostRecentItem()

            controller.report(refused)
            model.onStopped()

            val progress = saved()
            assertEquals(at, progress?.position?.inWholeMilliseconds)
            assertTrue(isWatched(at, 2 * 60 * 60_000L).not())
        }
    }

    @Test
    fun `a link that stops at the very start is mended from the start`() = runPlayerTest {
        chooseDune()
        val model = viewModel()
        model.state.observe {
            controller.report(refused)

            assertEquals(2, controller.prepared.size)
            assertEquals(0L, controller.prepared.last().startPositionMs)
            assertNull(expectMostRecentItem().failure)
        }
    }
}
