package codes.afk.velvet.core.designsystem.theme

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Hanji's colour arithmetic (ADR 0020), ported from hanji-web's `packages/tokens/src/color.ts` so Velvet derives the
 * very values Hanji does from the same inputs. Colours are sRGB as `0xRRGGBB` ints (any alpha byte is ignored), and the
 * sums are made in doubles and rounded half up, as the TypeScript does (`Math.round`). Pure: no Android, no Compose.
 */
internal object ColorMath {
    private const val WHITE = 0xFFFFFF
    private const val BLACK = 0x000000

    /** The near-black ink Hanji draws on light fills. */
    const val NEAR_BLACK = 0x0B0A09

    /** `readable` darkens or lightens in steps of 2 %, at most 50 of them. */
    private const val READABLE_STEP = 0.02
    private const val READABLE_STEPS = 50

    /** WCAG's floor for body text. */
    const val AA = 4.5

    /** A dark ground, for `readable`: Hanji's luminance under a half. */
    private const val DARK_GROUND = 0.5

    /** Linear blend of [overlay] over [base] at [amount] (0 to 1): Hanji's surface steps and soft tints. */
    fun blend(base: Int, overlay: Int, amount: Double): Int {
        val t = amount.coerceIn(0.0, 1.0)
        return rgb(
            channel(red(base) + (red(overlay) - red(base)) * t),
            channel(green(base) + (green(overlay) - green(base)) * t),
            channel(blue(base) + (blue(overlay) - blue(base)) * t),
        )
    }

    /** Hanji's quick luminance, 0 to 1: Rec. 709 weights on the gamma-encoded channels. */
    fun luminance(color: Int): Double = (0.2126 * red(color) + 0.7152 * green(color) + 0.0722 * blue(color)) / 255.0

    /** WCAG 2's relative luminance. */
    fun relativeLuminance(color: Int): Double =
        0.2126 * linear(red(color)) + 0.7152 * linear(green(color)) + 0.0722 * linear(blue(color))

    /** WCAG 2's contrast ratio of two colours, 1 to 21. */
    fun contrast(a: Int, b: Int): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /**
     * Hanji's `readable`: [color] as text, nudged toward white on dark [grounds] (black on light ones) just far enough
     * that it reaches [minimum] on each ground and on its own soft tint there ([soft], the tint's mix). Unchanged when
     * it already reads, so a colour stays exact wherever it can.
     */
    fun readable(color: Int, grounds: IntArray, soft: Double = ACCENT_SOFT, minimum: Double = AA): Int {
        val tints = IntArray(grounds.size * 2)
        grounds.forEachIndexed { i, ground ->
            tints[2 * i] = ground
            tints[2 * i + 1] = blend(ground, color, soft)
        }
        val target = if (grounds.all { luminance(it) < DARK_GROUND }) WHITE else BLACK
        fun reads(candidate: Int) = tints.all { contrast(candidate, it) >= minimum }
        if (reads(color)) return color
        for (step in 1..READABLE_STEPS) {
            val candidate = blend(color, target, step * READABLE_STEP)
            if (reads(candidate)) return candidate
        }
        return target
    }

    /** The label ink for a fill of [color]: near-black or white, whichever has the higher contrast (hanji-web #1). */
    fun bestInkOn(color: Int): Int = if (contrast(color, NEAR_BLACK) >= contrast(color, WHITE)) NEAR_BLACK else WHITE

    /** How much of a colour its soft tint takes (`--accent-soft`): 14 %. */
    const val ACCENT_SOFT = 0.14

    fun red(color: Int): Int = (color shr 16) and 0xFF

    fun green(color: Int): Int = (color shr 8) and 0xFF

    fun blue(color: Int): Int = color and 0xFF

    fun rgb(red: Int, green: Int, blue: Int): Int = (red shl 16) or (green shl 8) or blue

    /** JavaScript's `Math.round` (halves go up), then into a channel's range. */
    private fun channel(value: Double): Int = floor(value + 0.5).toInt().coerceIn(0, 255)

    private fun linear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
}
