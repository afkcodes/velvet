package codes.afk.velvet.core.playback

import android.graphics.SurfaceTexture
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import codes.afk.velvet.core.model.PlaybackRequest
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
import org.robolectric.shadows.ShadowLooper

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

    private fun TestScope.started(): ControllerHarness {
        val harness = ControllerHarness(backgroundScope)
        harness.controller.pictureWatch.source = PictureSource {
            copies++
            scope
        }
        // Only a player with a surface draws a first frame.
        harness.player.setVideoSurface(Surface(SurfaceTexture(0)))
        harness.controller.prepare(PlaybackRequest(url = "https://cdn.example/film.mkv", title = "Film"))
        TestPlayerRunHelper.runUntilPlaybackState(harness.player, Player.STATE_READY)
        harness.controller.play()
        deliver(harness)
        return harness
    }

    /** Plays to [positionMs] and lets the controller's coroutines catch up with the player. */
    private fun TestScope.playTo(harness: ControllerHarness, positionMs: Long) {
        TestPlayerRunHelper.playUntilPosition(harness.player, 0, positionMs)
        deliver(harness)
    }

    // Renderer events hop between handlers, so the main looper needs a few turns; the controller's coroutines run on
    // the test's clock, which moves a sample's wait along.
    private fun TestScope.deliver(harness: ControllerHarness) {
        repeat(3) {
            harness.clock.advanceTime(1)
            ShadowLooper.idleMainLooper()
        }
        advanceTimeBy(SAMPLE_WAIT_MS)
        runCurrent()
    }

    @Test
    fun `the picture area settles as the film plays, and the next video starts unknown`() = runTest {
        val harness = started()
        playTo(harness, 10_500)
        playTo(harness, 21_000)

        assertEquals(scope.bars.area(), harness.controller.pictureArea.value)
        assertEquals(3, copies)

        harness.controller.prepare(PlaybackRequest(url = "https://cdn.example/next.mkv", title = "Next"))

        assertNull(harness.controller.pictureArea.value)
    }

    @Test
    fun `a seek samples the picture again where it lands`() = runTest {
        val harness = started()
        playTo(harness, 10_500)
        playTo(harness, 21_000)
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
    }
}
