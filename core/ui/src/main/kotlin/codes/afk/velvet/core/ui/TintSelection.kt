package codes.afk.velvet.core.ui

import androidx.compose.ui.graphics.Color
import codes.afk.velvet.core.designsystem.theme.TitleTint
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** One colour Palette found in artwork: an opaque 0xRRGGBB value and how many pixels have it. */
internal data class Swatch(val rgb: Int, val population: Int)

/** A colour in hue (degrees), saturation and value (both 0 to 1). */
internal data class Hsv(val hue: Float, val saturation: Float, val value: Float)

private const val DEGREES = 360f
private const val HUE_SEXTANT = 60f
private const val BYTE_MAX = 255f
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val BYTE_MASK = 0xFF

internal fun hsvOf(rgb: Int): Hsv {
    val r = (rgb shr RED_SHIFT and BYTE_MASK) / BYTE_MAX
    val g = (rgb shr GREEN_SHIFT and BYTE_MASK) / BYTE_MAX
    val b = (rgb and BYTE_MASK) / BYTE_MAX
    val top = max(r, max(g, b))
    val spread = top - min(r, min(g, b))
    val hue =
        when {
            spread == 0f -> 0f
            top == r -> HUE_SEXTANT * (((g - b) / spread) % 6f)
            top == g -> HUE_SEXTANT * ((b - r) / spread + 2f)
            else -> HUE_SEXTANT * ((r - g) / spread + 4f)
        }
    return Hsv((hue + DEGREES) % DEGREES, if (top == 0f) 0f else spread / top, top)
}

internal fun Hsv.toColor(): Color = Color.hsv(hue, saturation, value)

// Greys and near-blacks carry no accent. A swatch must also cover a visible part of the artwork, or one stray pixel of
// saturated colour would win.
private const val MIN_SATURATION = 0.2f
private const val MIN_VALUE = 0.3f
private const val MIN_SHARE = 0.02f

// Skin: hues of orange and peach at low to middle saturation. A face fills most of a poster, and an accent taken from
// it makes every title look the same; the penalty lets a vivid colour elsewhere win.
private const val SKIN_FROM = 10f
private const val SKIN_TO = 40f
private const val SKIN_MAX_SATURATION = 0.65f
private const val SKIN_FACTOR = 0.45f

/** How vivid and readable [swatch] is as an accent: saturation squared times value, less for skin tones. */
internal fun scoreOf(swatch: Swatch): Float {
    val hsv = hsvOf(swatch.rgb)
    if (hsv.saturation < MIN_SATURATION || hsv.value < MIN_VALUE) return 0f
    val skin = hsv.hue in SKIN_FROM..SKIN_TO && hsv.saturation <= SKIN_MAX_SATURATION
    return hsv.saturation * hsv.saturation * hsv.value * (if (skin) SKIN_FACTOR else 1f)
}

// The accent is spent on glow, progress and a button with dark ink on it, so its brightness is kept inside the range
// of the prototype's samples (#E18F70, #5BACF6, #79D1D8), where dark ink on it passes 4.5:1. Its companion is the same
// hue, deeper, for the spill behind text.
private val AccentSaturation = 0.42f..0.7f
private val AccentValue = 0.9f..0.97f
private const val DEEP_SATURATION_BOOST = 0.15f
private const val DEEP_MAX_SATURATION = 0.8f
private const val DEEP_VALUE = 0.34f

/**
 * The accent of an artwork from its [swatches]: the most vivid one that is not skin, with its brightness brought into
 * the readable range, or [TitleTint.Default] when the artwork has nothing vivid.
 */
internal fun chooseTint(swatches: List<Swatch>): TitleTint {
    val total = swatches.sumOf { it.population }.coerceAtLeast(1)
    val visible = swatches.filter { it.population.toFloat() / total >= MIN_SHARE }.ifEmpty { swatches }
    val best = visible.maxByOrNull(::scoreOf)
    if (best == null || scoreOf(best) <= 0f) return TitleTint.Default
    val hsv = hsvOf(best.rgb)
    val saturation = hsv.saturation.coerceIn(AccentSaturation)
    val accent = readable(Hsv(hsv.hue, saturation, hsv.value.coerceIn(AccentValue)))
    val deep = Hsv(hsv.hue, min(DEEP_MAX_SATURATION, saturation + DEEP_SATURATION_BOOST), DEEP_VALUE)
    return TitleTint(accent.toColor(), deep.toColor())
}

// Dark ink sits on the accent (the primary button), and blues are dark at any saturation: pale them until the ink
// reads.
private const val MIN_INK_CONTRAST = 4.5f
private const val PALING_STEP = 0.02f
private const val LUMINANCE_OFFSET = 0.05f

private fun readable(accent: Hsv): Hsv {
    var result = accent
    while (inkContrast(result.toColor()) < MIN_INK_CONTRAST && result.saturation > PALING_STEP) {
        result = result.copy(saturation = result.saturation - PALING_STEP)
    }
    return result
}

/** WCAG 2 contrast of [VelvetColors.ink] on the opaque [color]. */
private fun inkContrast(color: Color): Float {
    val light = relativeLuminance(color)
    val dark = relativeLuminance(VelvetColors.ink)
    return (light + LUMINANCE_OFFSET) / (dark + LUMINANCE_OFFSET)
}

private const val LINEAR_THRESHOLD = 0.04045f
private const val LINEAR_SLOPE = 12.92f
private const val GAMMA_OFFSET = 0.055f
private const val GAMMA_SCALE = 1.055f
private const val GAMMA = 2.4f
private const val LUMA_RED = 0.2126f
private const val LUMA_GREEN = 0.7152f
private const val LUMA_BLUE = 0.0722f

private fun relativeLuminance(color: Color): Float {
    fun linear(channel: Float): Float =
        if (channel <= LINEAR_THRESHOLD) channel / LINEAR_SLOPE else ((channel + GAMMA_OFFSET) / GAMMA_SCALE).pow(GAMMA)
    return LUMA_RED * linear(color.red) + LUMA_GREEN * linear(color.green) + LUMA_BLUE * linear(color.blue)
}
