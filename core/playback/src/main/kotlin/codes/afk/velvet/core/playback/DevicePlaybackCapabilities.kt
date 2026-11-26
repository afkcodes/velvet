package codes.afk.velvet.core.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import codes.afk.velvet.core.model.DolbyVisionPlayback
import codes.afk.velvet.core.model.DolbyVisionProfile
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.VideoCodec
import kotlin.math.min

// Software decoders play 1080p and below without dropping frames on the phones and TVs Velvet runs on; 4K in software
// is a slideshow (see HardwareFirstSelector), so a codec only a software decoder takes is limited to this height.
private val SOFTWARE_MAX_HEIGHT = Resolution.FullHd.height
private const val WIDESCREEN_WIDTH_NUMERATOR = 16
private const val WIDESCREEN_HEIGHT_DENOMINATOR = 9

/**
 * What the decoders of one codec take: the tallest picture a hardware decoder plays (0 when there is none) and whether
 * a software decoder exists.
 */
internal data class VideoDecoding(val hardwareMaxHeight: Int, val hasSoftware: Boolean) {
    fun decodes(resolution: Resolution): Boolean =
        resolution.height <= maxOf(hardwareMaxHeight, if (hasSoftware) SOFTWARE_MAX_HEIGHT else 0)
}

/**
 * How a Dolby Vision [profile] plays given the device's Dolby Vision [decoders], decided by the player's own route
 * ([DolbyVisionFallback.route], at the lowest level, as a release doesn't say its own): as Dolby Vision when a decoder
 * takes it, or for profile 7 when a decoder takes profile 8 and [canConvert] (libdovi loads here), as it is then
 * converted to 8.1 while it plays; else as its HEVC base layer (profiles 7 and 8, which `VideoRenderer` plays as
 * HDR10); else not at all (profile 5, which has no base layer). The player converts only on a screen that shows Dolby
 * Vision, which is asked apart ([PlaybackCapabilities.showsHdr]), as for profile 8 on such a screen.
 */
internal fun dolbyVisionPlayback(
    profile: DolbyVisionProfile,
    decoders: List<DolbyVisionDecoder>,
    canConvert: () -> Boolean,
): DolbyVisionPlayback {
    val stream = DolbyVisionStream(DolbyVisionStream.BaseCodec.HEVC, profile.number, level = 1)
    return when (DolbyVisionFallback.route(stream, decoders, canConvert)) {
        VideoRoute.CONVERT_TO_8_1 -> DolbyVisionPlayback.DolbyVision
        VideoRoute.BASE_LAYER -> DolbyVisionPlayback.BaseLayer
        // The stream goes to the decoder as it is: a Dolby Vision decoder takes it, or it has no base layer to play.
        VideoRoute.AS_IS ->
            if (decoders.any { decoder -> decoder.supports.any { it.profile == profile.number } }) {
                DolbyVisionPlayback.DolbyVision
            } else {
                DolbyVisionPlayback.None
            }
    }
}

/**
 * The lines of picture a screen with these [modes] shows at most: the short side of its largest mode, so a phone held
 * either way and a TV sending 1080p to a 4K panel both say what the panel shows. Null with no mode.
 */
internal fun screenHeightOf(modes: List<DisplayModeInfo>): Int? = modes.maxOfOrNull { min(it.widthPx, it.heightPx) }

/**
 * What this device does with a release's traits, from what the app already reads: the screen's HDR formats and modes,
 * the Dolby Vision decoders (see [DolbyVisionFallback.decodersOf]) and each codec's decoders. Each is read the first
 * time it is asked, once: the codec list takes tens of milliseconds, so ranking (which runs off the main thread) asks
 * first.
 */
internal class DevicePlaybackCapabilities(
    displayHdr: () -> Set<HdrFormat>,
    dolbyVisionDecoders: () -> List<DolbyVisionDecoder>,
    videoDecoding: (VideoCodec) -> VideoDecoding,
    profile7Converts: () -> Boolean,
    screenHeight: () -> Int? = { null },
) : PlaybackCapabilities {
    private val displayHdr by lazy(displayHdr)
    private val screenHeight by lazy(screenHeight)
    private val dolbyVisionDecoders by lazy(dolbyVisionDecoders)
    private val decoding = VideoCodec.entries.associateWith { codec -> lazy { videoDecoding(codec) } }
    // Asked only for profile 7 where a decoder takes profile 8, so libdovi loads only where it would be used.
    private val profile7Converts by lazy(profile7Converts)

    override fun dolbyVision(profile: DolbyVisionProfile): DolbyVisionPlayback =
        dolbyVisionPlayback(profile, dolbyVisionDecoders) { profile7Converts }

    override fun showsHdr(format: DynamicRange): Boolean =
        when (format) {
            DynamicRange.DolbyVision -> HdrFormat.DOLBY_VISION
            DynamicRange.Hdr10Plus -> HdrFormat.HDR10_PLUS
            DynamicRange.Hdr10 -> HdrFormat.HDR10
        } in displayHdr

    override fun decodes(codec: VideoCodec, resolution: Resolution): Boolean =
        decoding.getValue(codec).value.decodes(resolution)

    override fun screenHeight(): Int? = screenHeight
}

/**
 * This device's capabilities, asked of [context]'s display, of the decoders [selector] lists and, for profile 7, of
 * whether libdovi loads here ([profile7Converts]).
 */
@OptIn(UnstableApi::class)
internal fun deviceCapabilities(
    context: Context,
    selector: MediaCodecSelector = HardwareFirstSelector,
    profile7Converts: () -> Boolean = { LibDoviConverter.load() != null },
): PlaybackCapabilities =
    DevicePlaybackCapabilities(
        displayHdr = { displayHdrFormats(context) },
        dolbyVisionDecoders = { DolbyVisionFallback.decodersOf(selector) },
        videoDecoding = { codec -> videoDecodingOf(selector, codec) },
        profile7Converts = profile7Converts,
        screenHeight = { readDisplayModes(context)?.supported?.let(::screenHeightOf) },
    )

private fun mimeOf(codec: VideoCodec): String =
    when (codec) {
        VideoCodec.Avc -> MimeTypes.VIDEO_H264
        VideoCodec.Hevc -> MimeTypes.VIDEO_H265
        VideoCodec.Av1 -> MimeTypes.VIDEO_AV1
    }

@OptIn(UnstableApi::class)
internal fun videoDecodingOf(selector: MediaCodecSelector, codec: VideoCodec): VideoDecoding {
    val decoders =
        selector.getDecoderInfos(
            mimeOf(codec),
            /* requiresSecureDecoder= */ false,
            /* requiresTunnelingDecoder= */ false,
        )
    val (software, hardware) = decoders.partition { it.softwareOnly }
    return VideoDecoding(
        hardwareMaxHeight = hardware.maxOfOrNull(::tallestPlayedBy) ?: 0,
        hasSoftware = software.isNotEmpty(),
    )
}

/**
 * The tallest of the resolutions the decoder takes at a widescreen shape (7680x4320 for 8K, 3840x2160 for 4K). A
 * decoder that does not say is taken to play up to 4K, as nearly every hardware decoder does: 8K only when it says so.
 */
@OptIn(UnstableApi::class)
private fun tallestPlayedBy(decoder: MediaCodecInfo): Int {
    val sizes = decoder.capabilities?.videoCapabilities ?: return Resolution.Uhd.height
    return Resolution.entries
        .map { it.height }
        .firstOrNull { height ->
            sizes.isSizeSupported(height * WIDESCREEN_WIDTH_NUMERATOR / WIDESCREEN_HEIGHT_DENOMINATOR, height)
        } ?: 0
}
