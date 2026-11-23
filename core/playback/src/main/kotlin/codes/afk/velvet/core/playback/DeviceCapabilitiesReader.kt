package codes.afk.velvet.core.playback

import android.content.Context
import android.media.MediaCodecList
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioCapabilities
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Asks the device what it can do. The thin Android half of [DeviceCapabilities]: it reads the display, the codec list
 * and the audio output, and [mapCapabilities] turns the readings into Velvet's types.
 *
 * Reading builds the codec list, which takes tens of milliseconds, so [read] runs on [dispatcher] and is safe to call
 * from the main thread. Read again after the HDMI connection changes; the answer depends on the connected TV and
 * receiver.
 */
@OptIn(UnstableApi::class)
public class DeviceCapabilitiesReader(context: Context, private val dispatcher: CoroutineDispatcher) {
    private val context = context.applicationContext

    public suspend fun read(): DeviceCapabilities = withContext(dispatcher) { mapCapabilities(probe()) }

    private fun probe(): ProbeReading {
        val displayModes = readDisplayModes(context)
        return ProbeReading(
            displayHdrTypes = defaultDisplay(context)?.hdrTypes().orEmpty(),
            dolbyVisionCodecProfiles = dolbyVisionDecoderProfiles(),
            passthroughEncodings = supportedPassthroughEncodings(),
            displayModes = displayModes?.supported.orEmpty(),
            currentDisplayMode = displayModes?.current,
        )
    }

    private fun dolbyVisionDecoderProfiles(): List<Int> =
        MediaCodecList(MediaCodecList.REGULAR_CODECS)
            .codecInfos
            .filter { !it.isEncoder && MimeTypes.VIDEO_DOLBY_VISION in it.supportedTypes }
            .flatMap { codec ->
                codec.getCapabilitiesForType(MimeTypes.VIDEO_DOLBY_VISION).profileLevels.map { it.profile }
            }

    private fun supportedPassthroughEncodings(): List<Int> {
        val capabilities = AudioCapabilities.getCapabilities(context, PlaybackAudio.attributes, null, emptyList())
        return passthroughFormatByEncoding.keys.filter { capabilities.supportsEncoding(it) }
    }
}
