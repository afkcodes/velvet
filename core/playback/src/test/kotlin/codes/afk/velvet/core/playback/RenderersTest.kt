package codes.afk.velvet.core.playback

import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.DefaultMediaCodecAdapterFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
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

    @Test
    fun `the video renderer is the one that falls back to a Dolby Vision base layer`() {
        assertTrue(renderers().first { it.trackType == C.TRACK_TYPE_VIDEO } is VideoRenderer)
    }

    // A device with a plain HEVC decoder and no Dolby Vision decoder; the selector remembers what it was asked for.
    private class AskedSelector : MediaCodecSelector {
        val asked = mutableListOf<String>()

        override fun getDecoderInfos(
            mimeType: String,
            requiresSecureDecoder: Boolean,
            requiresTunnelingDecoder: Boolean,
        ): List<MediaCodecInfo> {
            asked += mimeType
            if (mimeType != MimeTypes.VIDEO_H265) return emptyList()
            return listOf(
                MediaCodecInfo.newInstance(
                    "c2.test.hevc",
                    mimeType,
                    mimeType,
                    /* capabilities= */ null,
                    /* hardwareAccelerated= */ true,
                    /* softwareOnly= */ false,
                    /* vendor= */ true,
                    /* forceDisableAdaptive= */ false,
                    /* forceSecure= */ false,
                )
            )
        }
    }

    private fun askedFor(codecs: String): List<String> {
        val selector = AskedSelector()
        VideoRenderer.create(
                RuntimeEnvironment.getApplication(),
                DefaultMediaCodecAdapterFactory(RuntimeEnvironment.getApplication()),
                selector,
                /* enableDecoderFallback= */ true,
                Handler(Looper.getMainLooper()),
                object : VideoRendererEventListener {},
                /* allowedJoiningTimeMs= */ 0,
            )
            .supportsFormat(
                Format.Builder()
                    .setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
                    .setCodecs(codecs)
                    .setWidth(3840)
                    .setHeight(2160)
                    .build()
            )
        return selector.asked
    }

    @Test
    fun `a profile 7 stream with no Dolby Vision decoder for it is looked up as HEVC`() {
        assertTrue(MimeTypes.VIDEO_H265 in askedFor("dvhe.07.06"))
    }

    @Test
    fun `a profile 5 stream is only ever looked up as Dolby Vision`() {
        assertEquals(listOf(MimeTypes.VIDEO_DOLBY_VISION), askedFor("dvhe.05.06").distinct())
    }
}
