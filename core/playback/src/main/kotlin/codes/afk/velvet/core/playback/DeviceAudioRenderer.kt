package codes.afk.velvet.core.playback

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCrypto
import android.media.MediaFormat
import android.os.Build
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/**
 * Media3's renderer for the device's own audio decoders, which tells [mix] when the stream it is about to hand the sink
 * is a Dolby one the device decodes ([isDolbyAudio]): that sound is the device's Dolby renderer's to mix, and Velvet
 * never mixes it down ([mixDownChannels]). FFmpeg's renderer says nothing, so a Dolby stream it decodes (a phone
 * without Dolby decoders playing Atmos as its 5.1 or 7.1 bed) is mixed as any other.
 *
 * It asks a decoder for float only when [asksDecoderForFloat]: Media3 asks every decoder whenever the sink takes float
 * directly, as Velvet's does.
 */
@OptIn(UnstableApi::class)
internal class DeviceAudioRenderer(
    parts: Parts,
    sink: AudioSink,
    private val mix: MixDown,
) :
    MediaCodecAudioRenderer(
        parts.context,
        parts.adapters,
        parts.selector,
        parts.enableDecoderFallback,
        parts.eventHandler,
        parts.eventListener,
        sink,
    ) {
    /** What Media3's default factory builds its audio renderer with. */
    class Parts(
        val context: Context,
        val adapters: MediaCodecAdapter.Factory,
        val selector: MediaCodecSelector,
        val enableDecoderFallback: Boolean,
        val eventHandler: Handler?,
        val eventListener: AudioRendererEventListener?,
    )

    // Media3 has asked for float (its sink takes float directly); a decoder that isn't to be asked is asked for the 16
    // bits it gives by default instead, said outright because MediaFormat can't drop a key before Android 10.
    override fun getMediaCodecConfiguration(
        codecInfo: MediaCodecInfo,
        format: Format,
        crypto: MediaCrypto?,
        codecOperatingRate: Float,
    ): MediaCodecAdapter.Configuration {
        val configuration = super.getMediaCodecConfiguration(codecInfo, format, crypto, codecOperatingRate)
        val asked = configuration.mediaFormat
        val float =
            asked.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                asked.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
        if (float && !asksDecoderForFloat(codecInfo.name, Build.VERSION.SDK_INT)) {
            asked.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
        }
        return configuration
    }

    // Media3 configures the sink in here, for the stream [format] describes.
    override fun onOutputFormatChanged(format: Format, mediaFormat: MediaFormat?) {
        mix.configuringDeviceDolby = isDolbyAudio(format.sampleMimeType)
        try {
            super.onOutputFormatChanged(format, mediaFormat)
        } finally {
            mix.configuringDeviceDolby = false
        }
    }
}

/**
 * Whether the device decoder named [decoderName] is asked for float on Android [sdkInt]: only a Codec2 decoder, named
 * "c2." as MediaCodec itself tells them apart, which exists from Android 10. Its float is its own where it computes
 * one: 24-bit FLAC keeps its 24 bits, Opus its overshoot.
 *
 * An OMX decoder (Android 9's own, the vendors' Dolby and DTS decoders) gives 16 bits. Asked for float, Android's
 * ACodec puts a converter after it whose float is those 16 bits widened, which Velvet's stage does as exactly
 * ([PcmReading]), and Android 9's ACodec drops that converter at the decoder's first change of format while its buffers
 * still need it: a native crash (`DataConverter::convert` on null; a Sony Bravia's MediaTek Dolby decoders, which mix
 * 5.1 to stereo as they start).
 */
internal fun asksDecoderForFloat(decoderName: String, sdkInt: Int): Boolean =
    sdkInt >= Build.VERSION_CODES.Q && decoderName.startsWith(CODEC2_PREFIX, ignoreCase = true)

private const val CODEC2_PREFIX = "c2."

/**
 * Dolby's codecs, whose device decoders render their objects and height themselves: Media3's list
 * (`DefaultTrackSelector.isDolbyAudio`: AC-3, E-AC-3, E-AC-3 JOC, AC-4) and TrueHD, which carries Atmos the same way.
 */
internal fun isDolbyAudio(sampleMimeType: String?): Boolean = sampleMimeType in dolbyAudio

private val dolbyAudio =
    setOf(
        MimeTypes.AUDIO_AC3,
        MimeTypes.AUDIO_E_AC3,
        MimeTypes.AUDIO_E_AC3_JOC,
        MimeTypes.AUDIO_AC4,
        MimeTypes.AUDIO_TRUEHD,
    )
