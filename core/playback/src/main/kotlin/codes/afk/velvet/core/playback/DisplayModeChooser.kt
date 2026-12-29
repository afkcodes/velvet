package codes.afk.velvet.core.playback

import kotlin.math.abs

/** The video the display should suit: its frame rate and, when known, its size (0 when unknown). */
internal data class ContentVideo(val frameRate: Float, val widthPx: Int, val heightPx: Int)

/**
 * Picks the display mode that shows a video without judder, by the player spec's rule: the content's exact rate or an
 * integer multiple of it, at a resolution that never has the device scale the picture down where the display could show
 * all of it (AGENTS.md rule 11).
 *
 * 1. A mode qualifies when its refresh rate is the content's frame rate times 1 to [MAX_MULTIPLE]. An exact match is
 *    within [RATE_TOLERANCE_HZ] per multiple. A near match is within [NEAR_TOLERANCE] of the mode's rate: 23.976 on a
 *    24 Hz mode repeats one frame every 42 s, far better than 3:2 pulldown at 60 Hz. 25 fps never matches 24 or 60.
 * 2. It must not show fewer pixels than the current mode, so matching the rate never costs sharpness and a smaller
 *    video (720p on a display at 1080p) never switches the display down.
 * 3. When the video is taller than the current mode (4K on a 4K TV whose output is set to 1080p) and a qualifying mode
 *    is at least as tall as the video, the display moves up to one, its resolution and rate in the same switch. Among
 *    those: one at least as wide as the video before one that isn't (a TV's PC modes, 1280 x 1024), an exact match
 *    before a near one, then the fewest pixels (2160p before 4320p on an 8K TV), then the lowest multiple, then the
 *    lowest id.
 * 4. Otherwise (the video fits the current mode, its size is unknown, or no mode tall enough has its rate, as on a TV
 *    whose only 4K mode is 60 Hz with a 23.976 film): an exact match before a near one, then the same resolution as the
 *    current mode (only a rate change can be seamless; a resolution change blanks the screen on many TVs), then the
 *    lowest multiple, then the fewest pixels, then the lowest id.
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
     * The film and broadcast rates the player spec lists; a content rate within [SNAP_HZ] of one becomes exactly it. A
     * rate told from a video's samples ([FrameRateEstimate]) is one of these or none.
     */
    val nominalRates = floatArrayOf(24_000f / 1001f, 24f, 25f, 30_000f / 1001f, 30f, 50f, 60_000f / 1001f, 60f)

    /** Rule 3: the display moves up to show every line of the video. */
    private val raisingResolution =
        compareBy<Candidate> { !it.wholeWidth }
            .thenBy { !it.exact }
            .thenBy { it.mode.pixels }
            .thenBy { it.multiple }
            .thenBy { it.mode.id }

    /** Rule 4: the resolution stays wherever the rate allows. */
    private val keepingResolution =
        compareBy<Candidate> { !it.exact }
            .thenBy { !it.sameResolution }
            .thenBy { it.multiple }
            .thenBy { it.mode.pixels }
            .thenBy { it.mode.id }

    fun choose(modes: List<DisplayModeInfo>, current: DisplayModeInfo, content: ContentVideo): DisplayModeInfo? {
        if (content.frameRate <= 0f) return null
        val rate = snapToNominal(content.frameRate)
        val candidates =
            modes
                .filter { it.pixels >= current.pixels }
                .mapNotNull { mode ->
                    match(rate, mode)?.let { (multiple, exact) ->
                        Candidate(mode, multiple, exact, mode.hasSizeOf(current), mode.widthPx >= content.widthPx)
                    }
                }
        val tallEnough =
            if (content.heightPx > current.heightPx) candidates.filter { it.mode.heightPx >= content.heightPx }
            else emptyList()
        return if (tallEnough.isNotEmpty()) {
            tallEnough.minWithOrNull(raisingResolution)?.mode
        } else {
            candidates.minWithOrNull(keepingResolution)?.mode
        }
    }

    private class Candidate(
        val mode: DisplayModeInfo,
        val multiple: Int,
        val exact: Boolean,
        val sameResolution: Boolean,
        val wholeWidth: Boolean,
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
