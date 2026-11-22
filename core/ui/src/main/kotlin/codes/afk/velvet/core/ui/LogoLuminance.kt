package codes.afk.velvet.core.ui

/**
 * Logos darker than this on average (0 to 1) would vanish on the black ground, so they are drawn as white silhouettes.
 */
internal const val DARK_LOGO_BELOW = 0.33f

private const val ALPHA_SHIFT = 24
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val BYTE_MASK = 0xFF
private const val BYTE_MAX = 255f
private const val LUMA_R = 0.2126f
private const val LUMA_G = 0.7152f
private const val LUMA_B = 0.0722f

/**
 * The mean brightness (0 to 1) of the logo in [argb] pixels, counting each pixel by its opacity: the transparent
 * background of a PNG logo says nothing about the logo. A logo with no visible pixel is not dark; there is nothing to
 * hide.
 */
internal fun meanLogoLuminance(argb: IntArray): Float {
    var weighted = 0f
    var opacity = 0f
    for (pixel in argb) {
        val alpha = (pixel ushr ALPHA_SHIFT and BYTE_MASK) / BYTE_MAX
        val luma =
            LUMA_R * (pixel shr RED_SHIFT and BYTE_MASK) +
                LUMA_G * (pixel shr GREEN_SHIFT and BYTE_MASK) +
                LUMA_B * (pixel and BYTE_MASK)
        weighted += alpha * luma / BYTE_MAX
        opacity += alpha
    }
    return if (opacity == 0f) 1f else weighted / opacity
}
