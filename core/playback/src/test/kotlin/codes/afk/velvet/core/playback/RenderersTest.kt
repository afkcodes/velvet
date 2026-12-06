package codes.afk.velvet.core.playback

import android.media.AudioFormat
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessorChain
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.DefaultMediaCodecAdapterFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import codes.afk.velvet.core.testing.FakeLogger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        ExoPlayers.renderersFactory(RuntimeEnvironment.getApplication(), PlaybackTuning(), FakeLogger())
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
        val ffmpegSink = checkNotNull(sinkOf(ffmpeg))

        assertTrue(sinkOf(device) is DelayedAudioSink)
        // Through a view of it that takes float only, so FFmpeg decodes every codec to float.
        assertTrue(ffmpegSink is FloatDecodingSink)
        assertSame(sinkOf(device), fieldOf<AudioSink>(ffmpegSink, ForwardingAudioSink::class.java))
    }

    @Test
    fun `whatever decodes the sound, Velvet's stage shapes it in float before Media3's sink writes it as float`() {
        val sink = checkNotNull(sinkOf(audioRenderers().first()))
        val following = fieldOf<AudioSink>(sink, ForwardingAudioSink::class.java)
        val stage = fieldOf<AudioSink>(following, ForwardingAudioSink::class.java)
        val inner = fieldOf<AudioSink>(stage, ForwardingAudioSink::class.java)
        val chain = fieldOf<AudioProcessorChain>(inner, DefaultAudioSink::class.java)
        val pcm51 = Util.getPcmFormat(C.ENCODING_PCM_16BIT, 6, 48_000)

        assertTrue(following is MixFollowingSink)
        assertTrue(stage is ShapingSink)
        assertTrue(inner is DefaultAudioSink)
        // Media3's sink takes float as it is (its float output is on) and runs none of its own processors on it.
        assertEquals(
            AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY,
            inner.getFormatSupport(pcm51.buildUpon().setPcmEncoding(C.ENCODING_PCM_FLOAT).build()),
        )
        assertTrue(chain.audioProcessors.isEmpty())
        // Its output opens the AudioTrack in the encoding the layout's route takes.
        assertTrue(fieldOf<AudioOutputProvider>(inner, DefaultAudioSink::class.java) is RoutedOutputs)
    }

    @Test
    fun `the sinks let the decoders be asked for float, FFmpeg's for every codec, AC-3 included`() {
        val (device, ffmpeg) = audioRenderers()
        val deviceSink = checkNotNull(sinkOf(device))
        val ffmpegSink = checkNotNull(sinkOf(ffmpeg))
        val float51 = Util.getPcmFormat(C.ENCODING_PCM_FLOAT, 6, 48_000)
        val pcm51 = Util.getPcmFormat(C.ENCODING_PCM_16BIT, 6, 48_000)

        // MediaCodecAudioRenderer asks MediaCodec for float when the sink takes float directly (DeviceAudioRenderer
        // keeps the request for Codec2 decoders only, DecoderFloatTest), and needs the sink to take the 16 bits the
        // others give.
        assertEquals(AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY, deviceSink.getFormatSupport(float51))
        assertTrue(deviceSink.supportsFormat(pcm51))
        // FfmpegAudioRenderer.shouldOutputFloat: float, for every codec, when the sink takes no 16 bits ("we have no
        // choice"); with them it would keep AC-3 at 16 bits. It plays a format when the sink takes 16 bits or float.
        assertEquals(AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY, ffmpegSink.getFormatSupport(float51))
        assertEquals(AudioSink.SINK_FORMAT_UNSUPPORTED, ffmpegSink.getFormatSupport(pcm51))
        assertTrue(ffmpegSink.supportsFormat(float51))
        assertFalse(ffmpegSink.supportsFormat(pcm51))
    }

    @Test
    fun `the device's own decoders play through the renderer that says when they decode Dolby themselves`() {
        assertTrue(audioRenderers().first() is DeviceAudioRenderer)
    }

    @Test
    fun `when Velvet mixes 5_1 down, the sink opens its output in stereo float, and speed still applies`() {
        val sink = checkNotNull(sinkOf(audioRenderers().first()))
        var opened: AudioSink.AudioTrackConfig? = null
        sink.setListener(
            object : AudioSink.Listener {
                override fun onPositionDiscontinuity() = Unit

                override fun onUnderrun(bufferSize: Int, bufferSizeMs: Long, elapsedSinceLastFeedMs: Long) = Unit

                override fun onSkipSilenceEnabledChanged(skipSilenceEnabled: Boolean) = Unit

                override fun onAudioTrackInitialized(audioTrackConfig: AudioSink.AudioTrackConfig) {
                    opened = audioTrackConfig
                }
            }
        )
        val pcm51 =
            Format.Builder()
                .setSampleMimeType(MimeTypes.AUDIO_RAW)
                .setPcmEncoding(C.ENCODING_PCM_16BIT)
                .setChannelCount(6)
                .setSampleRate(48_000)
                .build()

        // A phone (Robolectric's device is one) whose output doesn't say what it takes: stereo, so Velvet mixes. 100
        // ms,
        // which Sonic takes enough of at 1.25x to give some out.
        sink.configure(AudioSink.AudioSinkConfig.Builder(pcm51).build())
        sink.playbackParameters = PlaybackParameters(1.25f)
        val buffer = ByteBuffer.allocateDirect(4_800 * 6 * 2).order(ByteOrder.nativeOrder())
        sink.handleBuffer(buffer, 0, 1)

        val output = checkNotNull(opened)
        assertEquals(C.ENCODING_PCM_FLOAT, output.encoding)
        assertEquals(AudioFormat.CHANNEL_OUT_STEREO, output.channelConfig)
        assertEquals(PlaybackParameters(1.25f), sink.playbackParameters)
    }

    // A field of [owner] declared by [declaring], found by its type.
    private inline fun <reified T> fieldOf(owner: Any, declaring: Class<*>): T {
        val field = declaring.declaredFields.first { T::class.java.isAssignableFrom(it.type) }
        field.isAccessible = true
        return field.get(owner) as T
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

    // A phone's Dolby Vision decoder: profile 8 up to 4K at 60.
    private val dolbyVisionDecoder =
        MediaCodecInfo.newInstance(
            "c2.dolby.decoder.hevc",
            MimeTypes.VIDEO_DOLBY_VISION,
            MimeTypes.VIDEO_DOLBY_VISION,
            CodecCapabilities().apply {
                profileLevels =
                    arrayOf(
                        CodecProfileLevel().apply {
                            profile = CodecProfileLevel.DolbyVisionProfileDvheSt
                            level = CodecProfileLevel.DolbyVisionLevelUhd60
                        }
                    )
            },
            /* hardwareAccelerated= */ true,
            /* softwareOnly= */ false,
            /* vendor= */ true,
            /* forceDisableAdaptive= */ false,
            /* forceSecure= */ false,
        )

    @Test
    fun `a converted track that goes back to its base layer leaves its Dolby Vision decoder for the HEVC one`() {
        val renderer =
            VideoRenderer.create(
                RuntimeEnvironment.getApplication(),
                DefaultMediaCodecAdapterFactory(RuntimeEnvironment.getApplication()),
                { mime, _, _ -> if (mime == MimeTypes.VIDEO_DOLBY_VISION) listOf(dolbyVisionDecoder) else emptyList() },
                /* enableDecoderFallback= */ true,
                Handler(Looper.getMainLooper()),
                object : VideoRendererEventListener {},
                /* allowedJoiningTimeMs= */ 0,
            )
        val converted = Profile7Conversion.asProfile81(DolbyVisionFormats.profile7, "libdovi 3.4.0")

        val asConverted = renderer.routed(converted)
        val asBaseLayer = renderer.routed(DolbyVisionFormats.profile7)

        assertSame(converted, asConverted)
        assertEquals(MimeTypes.VIDEO_H265, asBaseLayer.sampleMimeType)
        assertEquals(
            DecoderReuseEvaluation.REUSE_RESULT_NO,
            dolbyVisionDecoder.canReuseCodec(asConverted, asBaseLayer).result,
        )
    }
}
