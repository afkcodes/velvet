package codes.afk.velvet.core.playback

/** One way the display can be driven: a resolution at a refresh rate. [id] is the platform's `Display.Mode` id. */
public data class DisplayModeInfo(val id: Int, val widthPx: Int, val heightPx: Int, val refreshRateHz: Float) {
    internal val pixels: Long
        get() = widthPx.toLong() * heightPx
}
