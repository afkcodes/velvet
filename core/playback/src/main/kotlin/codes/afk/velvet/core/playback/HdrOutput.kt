package codes.afk.velvet.core.playback

/**
 * What the screen shows of a stream's HDR: null for standard dynamic range (the picture is tone-mapped down, or the
 * stream never was HDR), else the format that reaches the screen.
 *
 * A format the screen accepts is shown as it is. One it does not falls back to what the player can offer instead:
 * HDR10+ to HDR10, and Dolby Vision to its base layer, which the profile says (8.1 is HDR10, 8.4 is HLG, 7 and the bare
 * 8 are HDR10; 8.2 is SDR, and profile 5 has no base layer at all), when the screen accepts that.
 *
 * A profile 7 stream converted to 8.1 while it plays ([VideoDiagnostics.dolbyVisionConversion]) is played by a Dolby
 * Vision decoder, so it is Dolby Vision on a screen that accepts it, and its HDR10 base layer on one that doesn't, like
 * any other: pass its own profile ("7") and `baseLayerOnly` false.
 *
 * @param stream the HDR format of the stream, null for SDR.
 * @param dolbyVisionProfile the stream's Dolby Vision profile such as "8.1", when it is Dolby Vision.
 * @param display the HDR formats the screen accepts.
 * @param baseLayerOnly whether the decoder plays a Dolby Vision stream's base layer, as when the device has no Dolby
 *   Vision decoder for the profile and doesn't convert it: the screen then never gets Dolby Vision, whatever it
 *   accepts.
 */
public fun hdrShownOn(
    stream: HdrFormat?,
    dolbyVisionProfile: String?,
    display: Set<HdrFormat>,
    baseLayerOnly: Boolean = false,
): HdrFormat? {
    if (baseLayerOnly && stream == HdrFormat.DOLBY_VISION) {
        return dolbyVisionBaseLayer(dolbyVisionProfile)?.takeIf { it in display }
    }
    val fallback =
        when (stream) {
            HdrFormat.DOLBY_VISION -> dolbyVisionBaseLayer(dolbyVisionProfile)
            HdrFormat.HDR10_PLUS -> HdrFormat.HDR10
            HdrFormat.HDR10,
            HdrFormat.HLG,
            null -> null
        }
    return if (stream in display) stream else fallback?.takeIf { it in display }
}

/**
 * What a Dolby Vision stream's base layer is, from its [profile] such as "7" or "8.4"; null when it is SDR or absent.
 */
public fun dolbyVisionBaseLayer(profile: String?): HdrFormat? =
    when (profile) {
        "7",
        "8",
        "8.1" -> HdrFormat.HDR10
        "8.4" -> HdrFormat.HLG
        else -> null
    }
