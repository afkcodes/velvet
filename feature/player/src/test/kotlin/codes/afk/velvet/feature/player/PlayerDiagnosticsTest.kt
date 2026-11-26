package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.ConnectionSpeed
import codes.afk.velvet.core.model.Transport
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.testing.report
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen
internal class PlayerDiagnosticsTest : PlayerViewModelTestBase() {
    // --- errors ---------------------------------------------------------------------------------------------------

    @Test
    fun `a dropped connection offers to try again, and trying again resumes where it stopped`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            controller.report(PlaybackStatus.Error(PlaybackError.Network))
            val failed = expectMostRecentItem().playback
            assertEquals(PlaybackUi.Failed(FailureKind.Network), failed)

            model.transport.onRetry()

            assertEquals(listOf("retry", "play"), controller.commands.takeLast(2))
            assertEquals(PlaybackUi.Starting(0), expectMostRecentItem().playback)
        }
    }

    @Test
    fun `a link that is gone cannot be retried, only replaced`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            expectMostRecentItem()
            refuseLinkForGood(404)

            val failed = expectMostRecentItem().playback as PlaybackUi.Failed
            assertFalse(failed.kind.canRetry)
        }
    }

    @Test
    fun `an error saves where the viewer was`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            expectMostRecentItem()
            playing(positionMs = 17_000)
            controller.report(PlaybackStatus.Error(PlaybackError.Network))

            assertEquals(17.seconds, saved()?.position)
        }
    }

    @Test
    fun `the stats overlay is off until it is switched on from the menu, and then shows the diagnostics`() =
        runPlayerTest {
            choose()
            val model = viewModel()
            model.state.observe {
                assertNull(expectMostRecentItem().stats)
                controller.report(diagnostics)

                model.controls.onToggleStats()

                val stats = expectMostRecentItem().stats!!
                assertEquals("HEVC", stats.section("Video")["Codec"])
                assertEquals("3840 × 2160", stats.section("Video")["Size"])
                assertEquals("12 s", stats.section("Network")["Buffer"])

                model.controls.onToggleStats()
                assertNull(expectMostRecentItem().stats)
            }
        }

    // --- the connection -------------------------------------------------------------------------------------------

    @Test
    fun `each sustained-speed sample is remembered, and the stats show the usual speed`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            controller.speedSamples.emit(24_000_000)
            controller.speedSamples.emit(26_000_000)
            assertEquals(listOf(24_000_000L, 26_000_000L), speeds.recorded)

            speeds.speed.value = ConnectionSpeed(Transport.Wifi, 25_000_000)
            controller.report(diagnostics)
            model.controls.onToggleStats()

            assertEquals("25 Mb/s (Wi-Fi)", expectMostRecentItem().stats!!.section("Network")["Usual speed"])
        }
    }

    // --- sound ----------------------------------------------------------------------------------------------------

    @Test
    fun `audio that can't play here is said while the picture plays, in the state and in the stats`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            assertNull(expectMostRecentItem().soundNotice)
            controller.report(
                controller.playerState.copy(status = PlaybackStatus.Playing, unplayableAudio = listOf("DTS:X"))
            )

            val playing = expectMostRecentItem()
            assertEquals(PlaybackUi.Playing, playing.playback)
            assertEquals("This release's audio (DTS:X) can't play here.", playing.soundNotice?.message)

            model.controls.onToggleStats()
            val stats = expectMostRecentItem().stats!!
            assertEquals("DTS:X → no decoder here → no sound", stats.section("Audio")["Way out"])
        }
    }

    @Test
    fun `keep watching puts the no-sound notice away, and the film plays on`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            controller.report(
                controller.playerState.copy(status = PlaybackStatus.Playing, unplayableAudio = listOf("DTS:X"))
            )
            expectMostRecentItem()

            model.moments.onKeepWatchingSilent()

            val after = expectMostRecentItem()
            assertNull(after.soundNotice)
            assertEquals(PlaybackUi.Playing, after.playback)
        }
    }

    @Test
    fun `the video's frame rate and size are offered once known, for the display to match`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            assertNull(expectMostRecentItem().videoFrame)

            controller.report(diagnostics)

            assertEquals(VideoFrame(23.976f, 3840, 2160), expectMostRecentItem().videoFrame)
        }
    }

    @Test
    fun `with frame rate matching off in Settings the frame is never offered`() = runPlayerTest {
        preferences.update { it.copy(playback = it.playback.copy(matchFrameRate = false)) }
        choose()
        viewModel().state.observe {
            controller.report(diagnostics)

            assertNull(expectMostRecentItem().videoFrame)
        }
    }
}
