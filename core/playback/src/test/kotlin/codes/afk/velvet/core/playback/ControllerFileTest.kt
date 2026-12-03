package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import codes.afk.velvet.core.model.PlaybackRequest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

private const val LINK = "https://cdn.example/movie.mkv"

/** What the controller tells of the file it plays, and letting go of one that isn't the video. */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every state is seen as it comes
@RunWith(RobolectricTestRunner::class)
class ControllerFileTest {
    private val request = PlaybackRequest(LINK, "Dune")

    private fun ControllerHarness.settle() =
        repeat(3) {
            runUntilCommandsHandled()
            ShadowLooper.idleMainLooper()
        }

    @Test
    fun `a file's length is known before anything of it plays`() = runTest {
        val h = ControllerHarness(backgroundScope, durationMs = 30_000)
        val playedWhenKnown = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            h.controller.state.collect { if (it.durationMs != null) playedWhenKnown += h.drewFirstFrame }
        }

        h.controller.prepare(request)
        h.controller.play()
        h.runUntilState(Player.STATE_READY)
        h.settle()

        assertEquals(30_000L, h.controller.state.value.durationMs)
        assertFalse(playedWhenKnown.first())
    }

    @Test
    fun `its size is what the storage buffer learned of the file prepared, and of no other`() = runTest {
        val h = ControllerHarness(backgroundScope)
        h.controller.prepare(request)
        val key = StorageKeys.of(request).orEmpty()

        assertEquals(MediaFile(null), h.controller.state.value.file)

        h.parts.cursor.claim(Claim("velvet.another", 0, 100, 100, 100))
        h.runUntilState(Player.STATE_READY)
        h.settle()
        assertEquals(MediaFile(null), h.controller.state.value.file)

        h.parts.cursor.claim(Claim(key, 0, Claim.OPEN_ENDED, 5_000_000, 100))
        h.controller.play()
        h.settle()
        assertEquals(MediaFile(5_000_000), h.controller.state.value.file)
    }

    @Test
    fun `a stream that adapts is no file`() = runTest {
        val h = ControllerHarness(backgroundScope)

        h.controller.prepare(PlaybackRequest("https://cdn.example/live/master.m3u8", "Dune"))

        assertNull(h.controller.state.value.file)
    }

    @Test
    fun `what is discarded stops, with nothing left prepared, and other media plays after it`() = runTest {
        val h = ControllerHarness(backgroundScope, durationMs = 30_000)
        h.controller.prepare(request)
        h.controller.play()
        h.runUntilState(Player.STATE_READY)
        h.settle()

        h.controller.discard()
        h.settle()

        assertEquals(PlaybackStatus.Idle, h.controller.state.value.status)
        assertNull(h.controller.state.value.durationMs)
        assertFalse(h.player.playWhenReady)
        assertEquals(0, h.player.mediaItemCount)

        h.controller.prepare(PlaybackRequest("https://cdn.example/next.mkv", "Dune"))
        h.controller.play()
        h.runUntilState(Player.STATE_READY)
        h.settle()
        assertTrue(h.player.isPlaying)
        assertEquals(PlaybackStatus.Playing, h.controller.state.value.status)
    }

    @Test
    fun `discarding as soon as the length is known, nothing is drawn and nothing plays`() = runTest {
        val h = ControllerHarness(backgroundScope, durationMs = 30_000)
        val statuses = mutableListOf<PlaybackStatus>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            h.controller.state.collect {
                statuses += it.status
                if (it.durationMs != null) h.controller.discard()
            }
        }

        h.controller.prepare(request)
        h.controller.play()
        repeat(5) { h.settle() }

        assertEquals(PlaybackStatus.Idle, h.controller.state.value.status)
        assertFalse(h.drewFirstFrame)
        assertFalse(PlaybackStatus.Playing in statuses)
    }
}
