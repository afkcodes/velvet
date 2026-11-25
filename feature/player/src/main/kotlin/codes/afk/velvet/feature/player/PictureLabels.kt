package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.HdrFormat
import codes.afk.velvet.core.playback.VideoDiagnostics
import codes.afk.velvet.core.playback.dolbyVisionBaseLayer
import codes.afk.velvet.core.playback.hdrShownOn

/**
 * The picture's dynamic range and what this screen shows of it: "HDR10" when the screen takes it as it is, "Dolby
 * Vision 8.1 → HDR10" when the player falls back to what the screen accepts, "... → SDR" when it has to tone-map. A
 * Dolby Vision stream no Dolby Vision decoder plays says so: "Dolby Vision 7 → HDR10 base layer", and one converted for
 * a decoder that does says that: "Dolby Vision 7 → 8.1 (converted)".
 */
internal fun pictureLabel(video: VideoDiagnostics, display: Set<HdrFormat>): String {
    val stream = hdrLabel(video.hdr, video.dolbyVisionProfile)
    val conversion = video.dolbyVisionConversion
    return when {
        video.hdr == null -> stream
        video.baseLayerOnly && video.hdr == HdrFormat.DOLBY_VISION -> baseLayerLabel(stream, video, display)
        else -> {
            val played = if (conversion == null) stream else "$stream$STAT_ROUTE${conversion.toProfile} (converted)"
            val shown = hdrShownOn(video.hdr, video.dolbyVisionProfile, display)
            if (shown == video.hdr) played else "$played$STAT_ROUTE${hdrLabel(shown, null)}"
        }
    }
}

private fun baseLayerLabel(stream: String, video: VideoDiagnostics, display: Set<HdrFormat>): String {
    val base = dolbyVisionBaseLayer(video.dolbyVisionProfile)
    val shown = hdrShownOn(video.hdr, video.dolbyVisionProfile, display, baseLayerOnly = true)
    val label = "$stream$STAT_ROUTE${hdrLabel(base, null)} base layer"
    return if (shown == base) label else "$label$STAT_ROUTE${hdrLabel(shown, null)}"
}

/** An HDR format as its makers name it: "Dolby Vision 8.1", "HDR10+", "SDR" for none. */
internal fun hdrLabel(hdr: HdrFormat?, dolbyVisionProfile: String?): String =
    when (hdr) {
        null -> "SDR"
        HdrFormat.DOLBY_VISION -> "Dolby Vision" + (dolbyVisionProfile?.let { " $it" } ?: "")
        HdrFormat.HDR10 -> "HDR10"
        HdrFormat.HDR10_PLUS -> "HDR10+"
        HdrFormat.HLG -> "HLG"
    }
