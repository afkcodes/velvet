package codes.afk.velvet.core.playback

import android.graphics.SurfaceTexture
import android.os.Looper
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.ConditionVariable
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.robolectric.RobolectricUtil
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import codes.afk.velvet.core.model.PlaybackRequest
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The controller's [PlayerController.pictureArea] on Media3's test player: sampled from the first frame as the film
 * plays, sampled again after a seek, and unknown again for each new video.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ControllerPictureAreaTest {
    private var copies = 0
    private val scope = PictureSample.Counted(Bars(14f / 108, 14f / 108, 0f, 0f), sharp = true)

    /** Prepared and showing its first frame, paused at the start. */
    private fun TestScope.started(): ControllerHarness {
        val harness = ControllerHarness(backgroundScope)
        harness.controller.pictureWatch.source = PictureSource {
            copies++
            scope
        }
        // Only a player with a surface draws a first frame.
        harness.player.setVideoSurface(Surface(SurfaceTexture(0)))
        harness.controller.prepare(PlaybackRequest(url = "https://cdn.example/film.mkv", title = "Film"))
        TestPlayerRunHelper.advance(harness.player).untilFirstFrameIsRendered()
        TestPlayerRunHelper.runUntilPlaybackState(harness.player, Player.STATE_READY)
        deliver(harness)
        return harness
    }

    /**
     * Plays [STEP_MS] on from where the film stands and stops, then lets the controller's coroutines catch up.
     *
     * The film must stand still while they read the playhead: Media3's own `playUntilPosition` leaves it playing on the
     * player's thread, so where they found it depended on how busy the machine was (issue #83). Here the player's
     * thread waits at the position until the pause is asked for. The pause can still land a little past the position
     * (the player's clock may move on while its thread waits), never before it, so each step is measured from where the
     * last one stopped: each is longer than the wait between samples, and each takes one sample.
     */
    private fun TestScope.playStep(harness: ControllerHarness) {
        val player = harness.player
        val paused = AtomicBoolean(false)
        player
            .createMessage { _, _ ->
                val pauseAsked = ConditionVariable()
                player.clock.createHandler(Looper.getMainLooper(), null).post {
                    harness.controller.pause()
                    paused.set(true)
                    pauseAsked.open()
                }
                player.clock.onThreadBlocked()
                pauseAsked.block()
            }
            .setPosition(player.currentPosition + STEP_MS)
            .send()
        harness.controller.play()
        // Timed on the player's clock, which moves only as the film does, with room for the step: the main looper's own
        // clock runs ahead through its delayed tasks while a busy machine holds the player's thread back.
        RobolectricUtil.runMainLooperUntil({ paused.get() }, STEP_MS + RobolectricUtil.DEFAULT_TIMEOUT_MS, player.clock)
        deliver(harness)
    }

    /**
     * Delivers what the player has to say and moves the test's clock past a sample's wait, with the film standing
     * still: the controller's coroutines run on the test's clock and read the playhead where the test left it.
     */
    private fun TestScope.deliver(harness: ControllerHarness) {
        TestPlayerRunHelper.runUntilPendingCommandsAreFullyHandled(harness.player)
        advanceTimeBy(SAMPLE_WAIT_MS)
        runCurrent()
    }

    @Test
    fun `the picture area settles as the film plays, and the next video starts unknown`() = runTest {
        val harness = started()
        playStep(harness)
        playStep(harness)

        assertEquals(scope.bars.area(), harness.controller.pictureArea.value)
        assertEquals(3, copies)

        harness.controller.prepare(PlaybackRequest(url = "https://cdn.example/next.mkv", title = "Next"))

        assertNull(harness.controller.pictureArea.value)
    }

    @Test
    fun `a seek samples the picture again where it lands`() = runTest {
        val harness = started()
        playStep(harness)
        playStep(harness)
        val before = copies

        harness.controller.seekTo(60_000)
        TestPlayerRunHelper.runUntilPlaybackState(harness.player, Player.STATE_READY)
        deliver(harness)

        assertEquals(before + 1, copies)
        assertEquals(scope.bars.area(), harness.controller.pictureArea.value)
    }

    private companion object {
        /** Longer than any wait between looks at the playhead (10 s). */
        const val SAMPLE_WAIT_MS = 10_000L

        /** A little longer than the 10 s of playback between samples. */
        const val STEP_MS = 10_500L
    }
}
