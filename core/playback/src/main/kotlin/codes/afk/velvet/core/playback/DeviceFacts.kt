package codes.afk.velvet.core.playback

import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MediaLibraryInfo
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import java.util.Locale

/** The device, its Android version and the Media3 Velvet plays with: "POCO 22021211RG · Android 17 · Media3 1.11.1". */
@OptIn(UnstableApi::class)
internal object DeviceFacts {
    val current: DeviceDiagnostics by lazy {
        DeviceDiagnostics(
            model = modelName(Build.BRAND, Build.MODEL),
            androidVersion = Build.VERSION.RELEASE,
            media3Version = MediaLibraryInfo.VERSION,
        )
    }

    /**
     * The model as its maker brands it: "POCO 22021211RG", "Amazon AFTKA", or "Xiaomi 14" alone when it names the
     * brand.
     */
    fun modelName(brand: String, model: String): String =
        if (brand.isBlank() || model.lowercase(Locale.ROOT).startsWith(brand.lowercase(Locale.ROOT))) model
        else "${brand.replaceFirstChar { it.titlecase(Locale.ROOT) }} $model"
}

/**
 * Whether a decoder runs on hardware, as the device's codec list says (Media3 keeps it, read when the decoder was
 * chosen). Asked for the decoder of a format; the last answer is kept, since the decoder rarely changes.
 */
@OptIn(UnstableApi::class)
internal class DecoderHardware(private val decodersFor: (String) -> List<MediaCodecInfo> = ::deviceDecoders) {
    private var lastName: String? = null
    private var lastAnswer: Boolean? = null

    /** True on hardware, false in software; null when the codec list doesn't have [name] for [format]. */
    fun of(name: String, format: Format): Boolean? {
        if (name == lastName) return lastAnswer
        // A Dolby Vision stream may be played by its base layer's decoder, listed under that codec.
        val mimeTypes = listOfNotNull(format.sampleMimeType, MediaCodecUtil.getAlternativeCodecMimeType(format))
        val decoder = mimeTypes.firstNotNullOfOrNull { mime -> decodersFor(mime).firstOrNull { it.name == name } }
        lastName = name
        lastAnswer = decoder?.hardwareAccelerated
        return lastAnswer
    }
}

@OptIn(UnstableApi::class)
private fun deviceDecoders(mimeType: String): List<MediaCodecInfo> =
    try {
        MediaCodecUtil.getDecoderInfos(mimeType, false, false)
    } catch (_: MediaCodecUtil.DecoderQueryException) {
        emptyList()
    }
