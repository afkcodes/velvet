package codes.afk.velvet.core.playback

import android.media.AudioFormat
import android.media.MediaFormat
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.RendererConfiguration
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.drm.DrmSessionEventListener
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.test.utils.FakeSampleStream
import androidx.media3.test.utils.FakeSampleStream.FakeSampleStreamItem.END_OF_STREAM_ITEM
import androidx.media3.test.utils.FakeSampleStream.FakeSampleStreamItem.oneByteSample
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Which device decoders are asked for float. Media3 asks every one whenever the sink takes float directly, as Velvet's
 * does; an OMX decoder that can't give float then gets Android's converter after it, which Android 9 drops at the
 * decoder's first change of format while its buffers still need it: a native crash on a Sony Bravia's MediaTek Dolby
 * decoders, which mix 5.1 down to stereo as they start.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class DecoderFloatTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `only a Codec2 decoder on Android 10 or later is asked for float`() {
        val asked =
            listOf(
                // The Bravia's (Android 9, OMX only): its Dolby and DTS DSP decoders and Android's own.
                Triple("OMX.MTK.AUDIO.DECODER.DSPAC3", 28, false),
                Triple("OMX.MTK.AUDIO.DECODER.DSPEAC3", 28, false),
                Triple("OMX.MTK.AUDIO.DECODER.DSPDTS", 28, false),
                Triple("OMX.google.aac.decoder", 28, false),
                Triple("OMX.google.flac.decoder", 28, false),
                // Codec2 on Android 9 was an experiment behind a system property; never asked there.
                Triple("c2.android.aac.decoder", 28, false),
                // OMX decoders on later Android: a Fire TV's and a TV's vendor Dolby decoders.
                Triple("OMX.dolby.eac3.decoder", 30, false),
                Triple("OMX.amlogic.ac3.decoder.awesome", 30, false),
                Triple("OMX.MTK.AUDIO.DECODER.DSPEAC3", 34, false),
                // A name that is neither: MediaCodec would not give it to Codec2.
                Triple("MTK.AUDIO.DECODER.EAC3", 34, false),
                // Codec2 decoders, Android's own and the vendors', whose float is their own.
                Triple("c2.android.flac.decoder", 29, true),
                Triple("c2.android.opus.decoder", 33, true),
                Triple("c2.dolby.eac3.decoder", 34, true),
                Triple("C2.MTK.AUDIO.DECODER.EAC3", 31, true),
            )
        for ((decoder, sdk, float) in asked) {
            assertEquals("$decoder on $sdk", float, asksDecoderForFloat(decoder, sdk))
        }
    }

    @Test
    @Config(sdk = [28])
    fun `on Android 9 the TV's Dolby decoders and Android's own are asked for 16 bits, never float`() {
        for (decoder in listOf("OMX.MTK.AUDIO.DECODER.DSPEAC3", "OMX.MTK.AUDIO.DECODER.DSPAC3")) {
            assertEquals(decoder, AudioFormat.ENCODING_PCM_16BIT, encodingAsked(decoder, eac3))
        }
        assertEquals(AudioFormat.ENCODING_PCM_16BIT, encodingAsked("OMX.google.aac.decoder", aac))
    }

    @Test
    fun `an OMX decoder is never asked for float, a Codec2 one is`() {
        assertEquals(AudioFormat.ENCODING_PCM_16BIT, encodingAsked("OMX.MTK.AUDIO.DECODER.DSPEAC3", eac3))
        assertEquals(AudioFormat.ENCODING_PCM_FLOAT, encodingAsked("c2.dolby.eac3.decoder", eac3))
        assertEquals(AudioFormat.ENCODING_PCM_FLOAT, encodingAsked("c2.android.aac.decoder", aac))
    }

    private val eac3 =
        Format.Builder().setSampleMimeType(MimeTypes.AUDIO_E_AC3).setChannelCount(6).setSampleRate(48_000).build()

    private val aac =
        Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).setChannelCount(2).setSampleRate(48_000).build()

    /**
     * The PCM encoding the device's renderer asks [decoder] for when it starts [format], as it plays for Velvet's sink
     * (which takes float directly); null when it asks for none. The decoder is never made: its configuration is kept as
     * MediaCodec would be given it, and the start fails there.
     */
    private fun encodingAsked(decoder: String, format: Format): Int? {
        val asked = ArrayList<MediaFormat>()
        val adapters = MediaCodecAdapter.Factory { configuration ->
            asked += configuration.mediaFormat
            throw IOException("No decoder in a test")
        }
        val parts =
            DeviceAudioRenderer.Parts(
                context,
                adapters,
                { mime, _, _ -> listOf(decoderInfo(decoder, mime)) },
                /* enableDecoderFallback= */ false,
                /* eventHandler= */ null,
                /* eventListener= */ null,
            )
        val sink = ShapingSink(mediaSink(context), PlaybackTuning(), MixDown(), RecordingLogger(), SoundRoutes())
        val renderer = DeviceAudioRenderer(parts, sink, MixDown())
        renderer.start(format)

        assertThrows(ExoPlaybackException::class.java) { renderer.render(0, 0) }

        val mediaFormat = asked.single()
        return if (mediaFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            mediaFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
        } else {
            null
        }
    }

    // Enabled on a stream of [format] whose first sample is ready, as the player enables it for a track it plays.
    private fun DeviceAudioRenderer.start(format: Format) {
        init(/* index= */ 0, PlayerId.UNSET, Clock.DEFAULT)
        val stream =
            FakeSampleStream(
                DefaultAllocator(/* trimOnReset= */ true, /* individualAllocationSize= */ 1_024),
                /* mediaSourceEventDispatcher= */ null,
                DrmSessionManager.DRM_UNSUPPORTED,
                DrmSessionEventListener.EventDispatcher(),
                format,
                listOf(oneByteSample(/* timeUs= */ 0, C.BUFFER_FLAG_KEY_FRAME), END_OF_STREAM_ITEM),
            )
        stream.writeData(/* startPositionUs= */ 0)
        enable(
            RendererConfiguration.DEFAULT,
            arrayOf(format),
            stream,
            /* positionUs= */ 0,
            /* joining= */ false,
            /* mayRenderStartOfStream= */ true,
            /* startPositionUs= */ 0,
            /* offsetUs= */ 0,
            MediaSource.MediaPeriodId(Any()),
        )
    }

    private fun decoderInfo(name: String, mimeType: String): MediaCodecInfo =
        MediaCodecInfo.newInstance(
            name,
            mimeType,
            mimeType,
            /* capabilities= */ null,
            /* hardwareAccelerated= */ true,
            /* softwareOnly= */ false,
            /* vendor= */ true,
            /* forceDisableAdaptive= */ false,
            /* forceSecure= */ false,
        )
}
