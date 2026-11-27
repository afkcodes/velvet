package codes.afk.velvet.core.playback

import android.media.AudioFormat
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import codes.afk.velvet.core.model.PlaybackRequest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

/** Night mode and dialogue boost reach the sink, and the state says when the sound can't be shaped. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class ControllerSoundTest {
    private fun TestScope.ready(): ControllerHarness {
        val harness = ControllerHarness(backgroundScope)
        harness.controller.prepare(PlaybackRequest(url = "https://cdn.example/movie.mkv", title = "t"))
        TestPlayerRunHelper.runUntilPlaybackState(harness.player, Player.STATE_READY)
        ShadowLooper.idleMainLooper()
        return harness
    }

    /** The sink opens its output for [encoding], as it does when the sound starts. */
    private fun ControllerHarness.outputOpens(encoding: Int) {
        player.analyticsCollector.onAudioTrackInitialized(
            AudioSink.AudioTrackConfig(encoding, 48_000, AudioFormat.CHANNEL_OUT_5POINT1, false, false, 65_536)
        )
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun `night mode and dialogue boost reach the sink's chain, and go again`() = runTest {
        val h = ready()

        h.controller.adjust(PlaybackAdjustments(nightMode = true, dialogueBoost = true))
        assertTrue(h.tuning.nightMode)
        assertTrue(h.tuning.dialogueBoost)

        h.controller.adjust(PlaybackAdjustments(dialogueBoost = true))
        assertFalse(h.tuning.nightMode)
        assertTrue(h.tuning.dialogueBoost)
    }

    @Test
    fun `the state says when the sound goes to a receiver as it is, and not while it is decoded here`() = runTest {
        val h = ready()
        assertFalse(h.controller.state.value.audioPassthrough)

        h.outputOpens(C.ENCODING_E_AC3)
        assertTrue(h.controller.state.value.audioPassthrough)

        h.outputOpens(C.ENCODING_PCM_16BIT)
        assertFalse(h.controller.state.value.audioPassthrough)
    }

    @Test
    fun `new media is taken as decoded until its own output opens`() = runTest {
        val h = ready()
        h.outputOpens(C.ENCODING_DOLBY_TRUEHD)

        h.controller.prepare(PlaybackRequest(url = "https://cdn.example/next.mkv", title = "t2"))
        ShadowLooper.idleMainLooper()

        assertFalse(h.controller.state.value.audioPassthrough)
    }
}
