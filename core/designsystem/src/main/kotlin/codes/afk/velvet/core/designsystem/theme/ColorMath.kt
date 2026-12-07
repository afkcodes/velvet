package codes.afk.velvet.core.designsystem.theme

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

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

    /** WCAG's floor for body text. */
    const val AA = 4.5

    /** How much of a colour its soft tint takes (`--accent-soft`): 14 %. */
    const val ACCENT_SOFT = 0.14

    /** `readable` darkens or lightens in steps of 2 %, at most 50 of them. */
    private const val READABLE_STEP = 0.02
    private const val READABLE_STEPS = 50

    /** Where the TV focus's ink starts in HSL lightness: deep on a light accent, near-white on a deep one. */
    private const val DEEP_INK_LIGHTNESS = 0.16
    private const val LIGHT_INK_LIGHTNESS = 0.97

    /** How far the focus's ink moves away from its accent per step while it does not read yet. */
    private const val INK_STEP = 0.01

    /** A dark ground, for `readable`: Hanji's luminance under a half. */
    private const val DARK_GROUND = 0.5

    /** Rec. 709's weights, which both luminances use. */
    private const val RED_WEIGHT = 0.2126
    private const val GREEN_WEIGHT = 0.7152
    private const val BLUE_WEIGHT = 0.0722

    /** WCAG's flare, added to both luminances of a contrast ratio. */
    private const val FLARE = 0.05

    /** sRGB's transfer function, as WCAG 2 writes it. */
    private const val LINEAR_KNEE = 0.03928
    private const val LINEAR_SLOPE = 12.92
    private const val GAMMA_OFFSET = 0.055
    private const val GAMMA_SCALE = 1.055
    private const val GAMMA = 2.4
    private const val HALF = 0.5

    /** Linear blend of [overlay] over [base] at [amount] (0 to 1): Hanji's surface steps and soft tints. */
    fun blend(base: Int, overlay: Int, amount: Double): Int {
        val t = amount.coerceIn(0.0, 1.0)
        fun mix(from: Int, to: Int) = channel(from + (to - from) * t)
        return Rgb.of(
            mix(Rgb.red(base), Rgb.red(overlay)),
            mix(Rgb.green(base), Rgb.green(overlay)),
            mix(Rgb.blue(base), Rgb.blue(overlay)),
        )
    }

    /** Hanji's quick luminance, 0 to 1: Rec. 709 weights on the gamma-encoded channels. */
    fun luminance(color: Int): Double =
        (RED_WEIGHT * Rgb.red(color) + GREEN_WEIGHT * Rgb.green(color) + BLUE_WEIGHT * Rgb.blue(color)) / Rgb.MAX

    /** WCAG 2's relative luminance. */
    fun relativeLuminance(color: Int): Double =
        RED_WEIGHT * linear(Rgb.red(color)) +
            GREEN_WEIGHT * linear(Rgb.green(color)) +
            BLUE_WEIGHT * linear(Rgb.blue(color))

    /** WCAG 2's contrast ratio of two colours, 1 to 21. */
    fun contrast(a: Int, b: Int): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (max(la, lb) + FLARE) / (min(la, lb) + FLARE)
    }

    /**
     * Hanji's `readable`: [color] as text, nudged toward white on dark [grounds] (black on light ones) just far enough
     * that it reaches [minimum] on each ground and on its own soft tint there ([soft], the tint's mix). Unchanged when
     * it already reads, so a colour stays exact wherever it can; the ground's opposite when nothing between does.
     */
    fun readable(color: Int, grounds: IntArray, soft: Double = ACCENT_SOFT, minimum: Double = AA): Int {
        val tints = grounds.flatMap { ground -> listOf(ground, blend(ground, color, soft)) }
        val target = if (grounds.all { luminance(it) < DARK_GROUND }) WHITE else BLACK
        return (0..READABLE_STEPS)
            .asSequence()
            .map { step -> blend(color, target, step * READABLE_STEP) }
            .firstOrNull { candidate -> tints.all { contrast(candidate, it) >= minimum } } ?: target
    }

    /** The label ink for a fill of [color]: near-black or white, whichever has the higher contrast (hanji-web #1). */
    fun bestInkOn(color: Int): Int = if (contrast(color, NEAR_BLACK) >= contrast(color, WHITE)) NEAR_BLACK else WHITE

    /**
     * The words and glyphs on the TV focus's solid fill of [color] (ADR 0020, amended 2026-12-07): an ink in [color]'s
     * own hue and saturation, deep when [deep] (HSL lightness .16, for a dark paper's light accent), else near-white
     * (.97, for the light paper's deep one), moved further from [color] a step of .01 at a time only until it reads at
     * [AA] on it; black or white when nothing short of them does.
     */
    fun focusInkOn(color: Int, deep: Boolean): Int {
        val start = if (deep) DEEP_INK_LIGHTNESS else LIGHT_INK_LIGHTNESS
        val end = if (deep) 0.0 else 1.0
        val steps = (abs(end - start) / INK_STEP).roundToInt()
        return (0..steps)
            .asSequence()
            .map { step -> atLightness(color, start + (end - start) * step / steps) }
            .firstOrNull { ink -> contrast(ink, color) >= AA } ?: if (deep) BLACK else WHITE
    }

    /**
     * [color]'s hue and saturation (capped at 1) at HSL [lightness]: each channel keeps its place between the colour's
     * lowest and highest channel, which is its hue, and the spread between them follows the saturation.
     */
    private fun atLightness(color: Int, lightness: Double): Int {
        val red = Rgb.red(color)
        val green = Rgb.green(color)
        val blue = Rgb.blue(color)
        val high = maxOf(red, green, blue)
        val low = minOf(red, green, blue)
        val own = (high + low) / Rgb.MAX * HALF
        val saturation = if (high == low) 0.0 else min(1.0, (high - low) / Rgb.MAX / (1 - abs(2 * own - 1)))
        val chroma = (1 - abs(2 * lightness - 1)) * saturation
        fun at(value: Int): Int {
            val place = if (high == low) 0.0 else (value - low).toDouble() / (high - low)
            return channel((lightness + chroma * (place - HALF)) * Rgb.MAX)
        }
        return Rgb.of(at(red), at(green), at(blue))
    }

    /** JavaScript's `Math.round` (halves go up), then into a channel's range. */
    private fun channel(value: Double): Int = floor(value + HALF).toInt().coerceIn(0, Rgb.MAX.toInt())

    private fun linear(channel: Int): Double {
        val c = channel / Rgb.MAX
        return if (c <= LINEAR_KNEE) c / LINEAR_SLOPE else ((c + GAMMA_OFFSET) / GAMMA_SCALE).pow(GAMMA)
    }
}

/** An sRGB colour's channels, as `0xRRGGBB` holds them. */
internal object Rgb {
    /** A channel's largest value. */
    const val MAX = 255.0

    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8
    private const val MASK = 0xFF

    fun red(color: Int): Int = (color shr RED_SHIFT) and MASK

    fun green(color: Int): Int = (color shr GREEN_SHIFT) and MASK

    fun blue(color: Int): Int = color and MASK

    fun of(red: Int, green: Int, blue: Int): Int = (red shl RED_SHIFT) or (green shl GREEN_SHIFT) or blue
}
