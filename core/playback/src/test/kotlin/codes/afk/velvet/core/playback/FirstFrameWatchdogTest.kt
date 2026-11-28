package codes.afk.velvet.core.playback

import android.graphics.SurfaceTexture
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.robolectric.RobolectricUtil
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import codes.afk.velvet.core.model.PlaybackRequest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

/**
 * A video that never draws a picture ends in an error. Time is the test scheduler's, a fake clock: the watchdog waits
 * on the coroutine scope, so the tests move it without waiting.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FirstFrameWatchdogTest {
    private val request = PlaybackRequest(url = "https://cdn.example/movie.mkv", title = "Dune")

    private fun TestScope.after(ms: Long) {
        testScheduler.advanceTimeBy(ms)
        testScheduler.runCurrent()
        ShadowLooper.idleMainLooper()
    }

    // The player runs its commands on its own thread and reports back through the main looper. Waiting only for the
    // main looper to be idle races that thread, so a command may land after the clock has moved; wait for it instead.
    private fun ControllerHarness.settle() {
        TestPlayerRunHelper.runUntilPendingCommandsAreFullyHandled(player)
        ShadowLooper.idleMainLooper()
    }

    private fun ControllerHarness.error() = (controller.state.value.status as? PlaybackStatus.Error)?.error

    // Starts the media and asks to play, the way the player screen does once it is ready.
    private fun TestScope.started(h: ControllerHarness): ControllerHarness {
        h.controller.prepare(request)
        TestPlayerRunHelper.runUntilPlaybackState(h.player, Player.STATE_READY)
        h.controller.play()
        h.settle()
        testScheduler.runCurrent()
        return h
    }

    @Test
    fun `a video that draws no frame fails as an unsupported format after 6 seconds of playing`() = runTest {
        val h = started(ControllerHarness(backgroundScope, rendersPicture = false))

        after(5_999)
        assertEquals(null, h.error())
        after(2)

        assertEquals(PlaybackError.UnsupportedFormat, h.error())
    }

    @Test
    fun `the failure stops the player, so no sound plays behind the error screen`() = runTest {
        val h = started(ControllerHarness(backgroundScope, rendersPicture = false))

        after(6_001)

        assertEquals(Player.STATE_IDLE, h.player.playbackState)
        assertFalse(h.player.isPlaying)
    }

    @Test
    fun `the failure says nothing of the link`() = runTest {
        val h = started(ControllerHarness(backgroundScope, rendersPicture = false))

        after(6_001)

        assertTrue(h.logger.lines.none { it.contains("cdn.example") })
    }

    @Test
    fun `a video that draws its first frame never fails`() = runTest {
        val h = ControllerHarness(backgroundScope)
        var drawn = false
        h.player.addListener(
            object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    drawn = true
                }
            }
        )
        h.player.setVideoSurface(Surface(SurfaceTexture(0)))
        started(h)
        // The first frame itself, the event that disarms the watchdog, heard from the start: the fake renderer may draw
        // it as soon as the player is ready. Playing on to a later position only added work that could outlast the
        // helper's real-time timeout while the whole build loads the machine.
        RobolectricUtil.runMainLooperUntil { drawn }
        ShadowLooper.idleMainLooper()

        after(60_000)

        assertEquals(null, h.error())
    }

    @Test
    fun `a paused player never fails, and the clock restarts when it plays again`() = runTest {
        val h = started(ControllerHarness(backgroundScope, rendersPicture = false))
        after(4_000)
        h.controller.pause()
        h.settle()
        after(60_000)
        assertEquals(null, h.error())

        h.controller.play()
        h.settle()
        testScheduler.runCurrent()
        after(5_999)
        assertEquals(null, h.error())
        after(2)

        assertEquals(PlaybackError.UnsupportedFormat, h.error())
    }

    @Test
    fun `media that never asked to play never fails`() = runTest {
        val h = ControllerHarness(backgroundScope, rendersPicture = false)
        h.controller.prepare(request)
        TestPlayerRunHelper.runUntilPlaybackState(h.player, Player.STATE_READY)
        ShadowLooper.idleMainLooper()

        after(60_000)

        assertEquals(null, h.error())
    }

    @Test
    fun `buffering for data never fails`() = runTest {
        val h = ControllerHarness(backgroundScope, behavior = SourceBehavior.Stalls, rendersPicture = false)
        h.controller.prepare(request)
        h.controller.play()
        ShadowLooper.idleMainLooper()

        after(60_000)

        assertEquals(null, h.error())
        assertTrue(h.controller.state.value.status is PlaybackStatus.Buffering)
    }

    @Test
    fun `audio only never fails`() = runTest {
        val h =
            started(
                ControllerHarness(backgroundScope, tracks = listOf(TestFormats.audio("eng")), rendersPicture = false)
            )

        after(60_000)

        assertEquals(null, h.error())
    }

    @Test
    fun `new media starts the clock again`() = runTest {
        val h = started(ControllerHarness(backgroundScope, rendersPicture = false))
        after(4_000)

        h.controller.prepare(request.copy(url = "https://cdn.example/next.mkv"))
        TestPlayerRunHelper.runUntilPlaybackState(h.player, Player.STATE_READY)
        h.controller.play()
        ShadowLooper.idleMainLooper()
        after(4_000)
        assertEquals(null, h.error())
        after(2_001)

        assertEquals(PlaybackError.UnsupportedFormat, h.error())
    }

    @Test
    fun `trying again waits for a picture anew`() = runTest {
        val h = started(ControllerHarness(backgroundScope, rendersPicture = false))
        after(6_001)
        assertEquals(PlaybackError.UnsupportedFormat, h.error())

        h.controller.retry()
        TestPlayerRunHelper.runUntilPlaybackState(h.player, Player.STATE_READY)
        ShadowLooper.idleMainLooper()
        testScheduler.runCurrent()
        assertEquals(null, h.error())
        after(5_999)
        assertEquals(null, h.error())
        after(2)

        assertEquals(PlaybackError.UnsupportedFormat, h.error())
    }
}
