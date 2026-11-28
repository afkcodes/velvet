package codes.afk.velvet.core.playback

import android.content.Context
import android.media.MediaFormat
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/**
 * Media3's renderer for the device's own audio decoders, which tells [stereo] when the stream it is about to hand the
 * sink is a Dolby one the device decodes ([isDolbyAudio]): that sound is the device's Dolby renderer's to mix, and
 * Velvet never mixes it down ([mixesToStereo]). FFmpeg's renderer says nothing, so a Dolby stream it decodes (a phone
 * without Dolby decoders playing Atmos as its 5.1 or 7.1 bed) is mixed as any other.
 */
@OptIn(UnstableApi::class)
internal class DeviceAudioRenderer(
    parts: Parts,
    sink: AudioSink,
    private val stereo: StereoMix,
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

    // Media3 configures the sink in here, for the stream [format] describes.
    override fun onOutputFormatChanged(format: Format, mediaFormat: MediaFormat?) {
        stereo.configuringDeviceDolby = isDolbyAudio(format.sampleMimeType)
        try {
            super.onOutputFormatChanged(format, mediaFormat)
        } finally {
            stereo.configuringDeviceDolby = false
        }
    }
}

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
