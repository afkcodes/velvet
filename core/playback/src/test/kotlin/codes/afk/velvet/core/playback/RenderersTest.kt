package codes.afk.velvet.core.playback

import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The renderers the engine plays with, built the way the app builds them. The player gives a track to the first
 * renderer that can play it, so the order is the policy: the device first, FFmpeg only for what the device lacks.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class RenderersTest {
    private fun renderers(): List<Renderer> =
        ExoPlayers.renderersFactory(RuntimeEnvironment.getApplication(), PlaybackTuning())
            .createRenderers(
                Handler(Looper.getMainLooper()),
                object : VideoRendererEventListener {},
                object : AudioRendererEventListener {},
                {},
                {},
            )
            .toList()

    private fun audioRenderers() = renderers().filter { it.trackType == C.TRACK_TYPE_AUDIO }

    // The renderers keep their sink to themselves; it is found by its type, wherever in the class it sits.
    private fun sinkOf(renderer: Renderer): AudioSink? {
        val field =
            generateSequence<Class<*>>(renderer.javaClass) { it.superclass }
                .flatMap { it.declaredFields.asSequence() }
                .first { AudioSink::class.java.isAssignableFrom(it.type) }
        field.isAccessible = true
        return field.get(renderer) as AudioSink?
    }

    @Test
    fun `the device's audio decoders and passthrough come first, FFmpeg after them`() {
        val audio = audioRenderers()

        assertEquals(2, audio.size)
        assertTrue(audio[0] is MediaCodecAudioRenderer)
        assertTrue(audio[1] is FfmpegAudioRenderer)
    }

    @Test
    fun `FFmpeg writes to the same delayed sink, so the audio delay holds when it plays`() {
        val (device, ffmpeg) = audioRenderers()

        assertTrue(sinkOf(ffmpeg) is DelayedAudioSink)
        assertSame(sinkOf(device), sinkOf(ffmpeg))
    }

    @Test
    fun `the device's video decoder still comes first`() {
        assertTrue(renderers().first { it.trackType == C.TRACK_TYPE_VIDEO } is MediaCodecVideoRenderer)
    }
}
