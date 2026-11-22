package codes.afk.velvet.core.playback

import kotlin.math.abs

/** The video the display should suit: its frame rate and, when known, its size (0 when unknown). */
internal data class ContentVideo(val frameRate: Float, val widthPx: Int, val heightPx: Int) {
    val pixels: Long
        get() = widthPx.toLong() * heightPx
}

/**
 * Picks the display mode that shows a video without judder, by the player spec's rule: the content's exact rate or an
 * integer multiple of it.
 *
 * 1. A mode qualifies when its refresh rate is the content's frame rate times 1 to [MAX_MULTIPLE]. An exact match is
 *    within [RATE_TOLERANCE_HZ] per multiple. A near match is within [NEAR_TOLERANCE] of the mode's rate: 23.976 on a
 *    24 Hz mode repeats one frame every 42 s, far better than 3:2 pulldown at 60 Hz. 25 fps never matches 24 or 60.
 * 2. It must not show fewer pixels than the smaller of the current mode and the content, so matching the rate never
 *    costs sharpness. 4K content on a display currently driven at 1080p therefore stays at 1080p.
 * 3. Among qualifying modes: an exact match before a near one, then the same resolution as the current mode (a
 *    resolution change blanks the screen on many TVs), then the lowest multiple (24 Hz before 120 Hz), then the fewest
 *    pixels, then the lowest id.
 *
 * Returns the current mode when it already is the best choice, and null when no mode qualifies.
 */
internal object DisplayModeChooser {
    private const val MAX_MULTIPLE = 5
    private const val RATE_TOLERANCE_HZ = 0.015f
    private const val SNAP_HZ = 0.05f

    // 24000/1001 against 24 differs by 0.0999%; the extra digit absorbs float rounding.
    private const val NEAR_TOLERANCE = 0.00101f

    /**
     * The film and broadcast rates the player spec lists; a content rate within [SNAP_HZ] of one becomes exactly it.
     */
    private val nominalRates = floatArrayOf(24_000f / 1001f, 24f, 25f, 30_000f / 1001f, 30f, 50f, 60_000f / 1001f, 60f)

    private val preference =
        compareBy<Candidate> { !it.exact }
            .thenBy { !it.sameResolution }
            .thenBy { it.multiple }
            .thenBy { it.mode.pixels }
            .thenBy { it.mode.id }

    fun choose(modes: List<DisplayModeInfo>, current: DisplayModeInfo, content: ContentVideo): DisplayModeInfo? {
        if (content.frameRate <= 0f) return null
        val rate = snapToNominal(content.frameRate)
        val floor = if (content.pixels > 0) minOf(current.pixels, content.pixels) else current.pixels
        return modes
            .mapNotNull { mode ->
                match(rate, mode)?.let { (multiple, exact) ->
                    Candidate(mode, multiple, exact, mode.hasSizeOf(current))
                }
            }
            .filter { it.mode.pixels >= floor }
            .minWithOrNull(preference)
            ?.mode
    }

    private class Candidate(
        val mode: DisplayModeInfo,
        val multiple: Int,
        val exact: Boolean,
        val sameResolution: Boolean,
    )

    private fun snapToNominal(rate: Float): Float =
        nominalRates.minByOrNull { abs(it - rate) }?.takeIf { abs(it - rate) <= SNAP_HZ } ?: rate

    /** The lowest multiple at which [mode] runs at [contentRate] or nearly so, and whether it does so exactly. */
    private fun match(contentRate: Float, mode: DisplayModeInfo): Pair<Int, Boolean>? =
        (1..MAX_MULTIPLE)
            .firstOrNull { abs(mode.refreshRateHz - contentRate * it) <= NEAR_TOLERANCE * mode.refreshRateHz }
            ?.let { it to (abs(mode.refreshRateHz - contentRate * it) <= RATE_TOLERANCE_HZ * it) }

    private fun DisplayModeInfo.hasSizeOf(other: DisplayModeInfo): Boolean =
        widthPx == other.widthPx && heightPx == other.heightPx
}
