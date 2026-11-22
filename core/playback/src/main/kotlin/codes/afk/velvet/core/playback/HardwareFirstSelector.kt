package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/**
 * Media3's default order is the platform's, which lists hardware decoders before software ones on nearly every device
 * but doesn't promise it. A 4K stream in software on a Fire TV Stick drops most of its frames, so hardware goes first
 * by rule. Software stays in the list as the fallback, and Media3 still tries first whichever decoder supports the
 * format.
 */
@OptIn(UnstableApi::class)
internal object HardwareFirstSelector : MediaCodecSelector {
    override fun getDecoderInfos(
        mimeType: String,
        requiresSecureDecoder: Boolean,
        requiresTunnelingDecoder: Boolean,
    ): List<MediaCodecInfo> =
        hardwareFirst(
            MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
        )

    /** Software-only decoders go after the others; each group keeps the platform's order. */
    fun hardwareFirst(decoders: List<MediaCodecInfo>): List<MediaCodecInfo> = decoders.sortedBy { it.softwareOnly }
}
