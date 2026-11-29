package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import codes.afk.velvet.core.model.PlaybackRequest
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The harness's waits fail, saying what they waited for, instead of hanging (issue #94): at once when nothing more can
 * happen, and after their time on the player's clock while the player still has work ahead of it.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class ControllerHarnessTest {
    private val request = PlaybackRequest(url = "https://cdn.example/movie.mkv", title = "Dune")

    @Test
    fun `a wait on a player given nothing fails at once, naming what it waited for`() = runTest {
        val harness = ControllerHarness(backgroundScope)

        val failure =
            assertThrows(AssertionError::class.java) {
                harness.runUntil("a first frame from a player given nothing") { harness.drewFirstFrame }
            }

        assertEquals(
            "waited for a first frame from a player given nothing, which can no longer come: nothing is left to " +
                "happen; the player is IDLE at 0 ms, paused, error null",
            failure.message,
        )
    }

    @Test
    fun `a wait the ended film can never meet fails at once`() = runTest {
        val harness = ControllerHarness(backgroundScope, durationMs = 2_000)
        harness.controller.prepare(request)
        harness.controller.play()
        harness.runUntilState(Player.STATE_ENDED)

        val failure =
            assertThrows(AssertionError::class.java) {
                harness.runUntil("the ended film to be ready again") {
                    harness.player.playbackState == Player.STATE_READY
                }
            }

        assertEquals(
            "waited for the ended film to be ready again, which can no longer come: nothing is left to happen; the " +
                "player is ENDED at 2000 ms, playing, error null",
            failure.message,
        )
    }

    @Test
    fun `a wait the paused player never meets runs out on the player's clock, which its work moves`() = runTest {
        val harness = ControllerHarness(backgroundScope)
        harness.controller.prepare(request)
        harness.runUntilState(Player.STATE_READY)

        val failure =
            assertThrows(AssertionError::class.java) {
                harness.runUntil("the paused film to move", timeoutMs = 3_000) { harness.player.currentPosition > 0 }
            }

        assertEquals(
            "waited 3000 ms of the player's clock for the paused film to move; the player is READY at 0 ms, paused, " +
                "error null",
            failure.message,
        )
    }
}
