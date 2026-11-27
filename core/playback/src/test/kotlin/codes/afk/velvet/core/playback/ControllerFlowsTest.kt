package codes.afk.velvet.core.playback

import android.graphics.SurfaceTexture
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import app.cash.turbine.test
import codes.afk.velvet.core.model.PlaybackRequest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

/** The progress and diagnostics flows: what a progress bar and the stats overlay collect. */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ControllerFlowsTest {
    private val request = PlaybackRequest(url = "https://cdn.example/movie.mkv", title = "Dune")

    /** Plays 10 s of the fake media, onto a surface when [onSurface] (only then is a first frame drawn). */
    private fun TestScope.playing(onSurface: Boolean = false): ControllerHarness {
        val harness = ControllerHarness(backgroundScope)
        if (onSurface) harness.player.setVideoSurface(Surface(SurfaceTexture(0)))
        harness.controller.prepare(request)
        TestPlayerRunHelper.runUntilPlaybackState(harness.player, Player.STATE_READY)
        harness.controller.play()
        TestPlayerRunHelper.playUntilPosition(harness.player, 0, 10_000)
        // Renderer and analytics events hop between handlers, so the main looper needs a few turns to deliver them.
        repeat(3) {
            harness.clock.advanceTime(1)
            ShadowLooper.idleMainLooper()
        }
        return harness
    }

    @Test
    fun `progress is the initial zero before anyone collects and before anything is prepared`() = runTest {
        val h = ControllerHarness(backgroundScope)
        h.controller.progress.test {
            assertEquals(PlaybackProgress(0, 0, null), awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun `progress reports position, buffered position and duration while collected`() = runTest {
        val h = playing()
        h.controller.progress.test {
            runCurrent()
            val progress = expectMostRecentItem()
            assertTrue("position ${progress.positionMs}", progress.positionMs in 9_000..11_000)
            assertEquals(100_000L, progress.durationMs)
            assertTrue(progress.bufferedPositionMs >= progress.positionMs)
        }
    }

    @Test
    fun `progress refreshes four times a second`() = runTest {
        val h = playing()
        h.controller.progress.test {
            runCurrent()
            val first = expectMostRecentItem()
            TestPlayerRunHelper.playUntilPosition(h.player, 0, first.positionMs + 5_000)
            testScheduler.advanceTimeBy(249)
            testScheduler.runCurrent()
            expectNoEvents()
            testScheduler.advanceTimeBy(2)
            testScheduler.runCurrent()
            assertTrue(awaitItem().positionMs > first.positionMs + 4_000)
        }
    }

    @Test
    fun `diagnostics start empty`() = runTest {
        val h = ControllerHarness(backgroundScope)
        h.controller.diagnostics.test {
            val first = awaitItem()
            assertNull(first.video)
            assertNull(first.audio)
            assertNull(first.subtitles)
            assertNull(first.source.tracks)
            assertNull(first.network.startupMs)
        }
    }

    @Test
    fun `diagnostics tell the tracks, the frames, the start and the host, never the link`() = runTest {
        val h = playing(onSurface = true)
        h.controller.diagnostics.test {
            runCurrent()
            val diagnostics = expectMostRecentItem()
            assertEquals(TrackCounts(video = 1, audio = 1, subtitles = 0), diagnostics.source.tracks)
            assertEquals(TrackPlace(1, 1), diagnostics.audio?.track?.place)
            assertEquals("cdn.example", diagnostics.source.host)
            assertNotNull(diagnostics.video!!.frames)
            assertTrue(diagnostics.network.startupMs!! >= 0)
            assertEquals(0, diagnostics.network.stalls)
            assertFalse(diagnostics.toString().contains("movie.mkv"))
        }
    }

    @Test
    fun `diagnostics report what the decoders were given`() = runTest {
        val h = playing()
        h.controller.diagnostics.test {
            runCurrent()
            val diagnostics = expectMostRecentItem()
            val video = diagnostics.video!!
            assertEquals("HEVC", video.codec)
            assertEquals(3840, video.widthPx)
            assertEquals(2160, video.heightPx)
            assertEquals(23.976f, video.frameRate)
            assertNotNull(video.decoderName)
            val audio = diagnostics.audio!!
            assertEquals("AC-3", audio.codec)
            assertEquals(6, audio.channels)
            assertTrue(diagnostics.network.bufferedMs >= 0)
        }
    }

    @Test
    fun `diagnostics refresh once a second`() = runTest {
        val h = playing()
        h.controller.diagnostics.test {
            runCurrent()
            expectMostRecentItem()
            TestPlayerRunHelper.playUntilPosition(h.player, 0, 60_000)
            testScheduler.advanceTimeBy(999)
            testScheduler.runCurrent()
            expectNoEvents()
            testScheduler.advanceTimeBy(2)
            testScheduler.runCurrent()
            assertTrue(awaitItem().network.bufferedMs >= 0)
        }
    }

    @Test
    fun `the controller shows no cues before anything plays and none after release`() = runTest {
        val h = ControllerHarness(backgroundScope)
        assertEquals(SubtitleCues.None, h.controller.cues.value)

        h.controller.release()

        assertEquals(SubtitleCues.None, h.controller.cues.value)
    }

    @Test
    fun `preparing new media clears the diagnostics of the old`() = runTest {
        val h = playing()
        h.controller.prepare(request.copy(url = "https://cdn.example/next.mkv"))
        h.controller.diagnostics.test {
            runCurrent()
            assertNull(expectMostRecentItem().video)
        }
    }
}
