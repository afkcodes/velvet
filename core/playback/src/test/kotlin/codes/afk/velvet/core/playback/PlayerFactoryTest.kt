package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The real player and controller, built the way the app builds them. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class PlayerFactoryTest {
    @Test
    fun `the engine's player skips 10 seconds`() {
        val player = ExoPlayers.create(RuntimeEnvironment.getApplication(), StreamHeaders())
        assertEquals(10_000L, player.seekForwardIncrement)
        assertEquals(10_000L, player.seekBackIncrement)
        player.release()
    }

    @Test
    fun `the engine's audio is described as movie playback`() {
        val player = ExoPlayers.create(RuntimeEnvironment.getApplication(), StreamHeaders())
        assertEquals(C.USAGE_MEDIA, player.audioAttributes.usage)
        assertEquals(C.AUDIO_CONTENT_TYPE_MOVIE, player.audioAttributes.contentType)
        player.release()
    }

    @Test
    fun `the public factory gives an idle controller that can be released`() = runTest {
        val controller = createPlayerController(RuntimeEnvironment.getApplication(), backgroundScope, RecordingLogger())
        assertEquals(PlayerState(), controller.state.value)
        controller.release()
        assertTrue(controller.state.value.audioTracks.isEmpty())
    }
}
