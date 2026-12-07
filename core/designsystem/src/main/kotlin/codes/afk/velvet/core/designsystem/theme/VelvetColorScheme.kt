package codes.afk.velvet.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Every colour Velvet draws with, for one paper and one accent (ADR 0020): Hanji's roles (`--bg` to `--on-scrim`) and
 * the few Velvet adds over pictures (`vv.css`). Read it with `VelvetTheme.colors`; never write a colour in a feature.
 *
 * A scheme is made once per paper and accent ([of]) and kept, so changing either swaps one object and nothing is
 * computed while drawing. Its words: [fg] on [bg] is the ink, [fgDim] secondary words (4.5:1 on every surface),
 * [fgMute] what may be quieter still (3:1: glyphs, disabled). The accent marks only TV focus (a control's solid fill,
 * its label in [onAccentFocus]; a card's or a rich row's words), what is chosen ([accentSoft] fill, [accentText] label)
 * and progress ([accent]); status keeps its own colours with every accent.
 */
@Immutable
public class VelvetColorScheme private constructor(internal val paper: Paper, internal val accentChoice: Accent) {
    /** True on Ink and Charcoal: dark grounds, light words. */
    public val isDark: Boolean = paper.isDark

    private val own = paperColors(paper)

    /** The page. */
    public val bg: Color = opaque(own.bg)

    /** A ground a step lighter than [bg] (light paper: whiter). */
    public val bgSoft: Color = opaque(own.bgSoft)

    /** Cards and quiet fills (a segmented choice's capsule). */
    public val surface: Color = opaque(own.surface)

    /** What stands on the page: a choice card, a panel, a sheet. */
    public val surface2: Color = opaque(own.surface2)

    /** Hairlines; they read on every surface step. */
    public val line: Color = opaque(own.lineInk).copy(alpha = own.lineAlpha)

    /** Words and glyphs. */
    public val fg: Color = opaque(own.fg)

    /** Secondary words: meta, a card's second line, a count. */
    public val fgDim: Color = opaque(own.fgDim)

    /** The quietest ink: rings of a radio at rest, a grab handle. Never body text. */
    public val fgMute: Color = opaque(own.fgMute)

    /**
     * The accent's fill: progress, a chosen radio, a focused TV control's solid fill and the words of a focused card or
     * rich row, always exactly this colour (ADR 0020, amended 2026-12-07).
     */
    public val accent: Color = opaque(accentChoice.stop(isDark))

    /** Words on an [accent] fill: near-black or white, whichever reads better (hanji-web #1). */
    public val onAccent: Color = opaque(ColorMath.bestInkOn(accentChoice.stop(isDark)))

    /**
     * The words and glyphs of a focused TV control on its solid [accent] fill: an ink in the accent's own hue, at 4.5:1
     * or better on it (ADR 0020, amended 2026-12-07). On Ink and Charcoal, whose accents are the light stops, it is
     * deep (Scarlet's `#520400`); on Paper, whose accents are the deep stops, it is near-white (Scarlet's `#FDF2F1`).
     */
    public val onAccentFocus: Color = opaque(ColorMath.focusInkOn(accentChoice.stop(isDark), deep = isDark))

    /** What is chosen (a tab, a season, a filter): the accent at 14 % in the ground. */
    public val accentSoft: Color = soft(accentChoice.stop(isDark))

    /** The accent as words: on [bg] and on [accentSoft], at 4.5:1 or better. */
    public val accentText: Color = opaque(Ramp(accentChoice.light, accentChoice.dark).text(isDark))

    /** Ready, connected: green with every accent. */
    public val success: Color = opaque(StatusRamps.success.stop(isDark))
    public val successText: Color = opaque(StatusRamps.success.text(isDark))
    public val successSoft: Color = soft(StatusRamps.success.stop(isDark))

    /** Not ready yet, something to know ("Downloads first"): blue. */
    public val info: Color = opaque(StatusRamps.info.stop(isDark))
    public val infoText: Color = opaque(StatusRamps.info.text(isDark))
    public val infoSoft: Color = soft(StatusRamps.info.stop(isDark))

    /** Something is off (a fake, a clip): amber. */
    public val warning: Color = opaque(StatusRamps.warning.stop(isDark))
    public val warningText: Color = opaque(StatusRamps.warning.text(isDark, StatusRamps.WARNING_SOFT))
    public val warningSoft: Color = soft(StatusRamps.warning.stop(isDark), StatusRamps.WARNING_SOFT)

    /** It failed. Hanji's danger is the paper's own, not the accent's. */
    public val danger: Color = opaque(StatusRamps.danger.stop(isDark))
    public val dangerText: Color = opaque(ColorMath.readable(StatusRamps.danger.stop(isDark), intArrayOf(own.bg)))
    public val dangerSoft: Color = soft(StatusRamps.danger.stop(isDark))

    /** Black, on every paper: what darkens a picture. */
    public val scrim: Color = Color.Black

    /** The near-white words on [scrim] and on pictures, on every paper. */
    public val onScrim: Color = opaque(ON_SCRIM)

    /** A control over a picture carries its own dark (`--vv-over`): the scrim at 60 %. */
    public val over: Color = scrim.copy(alpha = 0.6f)

    /** And its hairline (`--vv-over-line`): the words' ink at 16 %. */
    public val overLine: Color = onScrim.copy(alpha = 0.16f)

    /** A secondary button's fill (`.hj-btn.secondary`): the ink at 8 %. */
    public val secondary: Color = fg.copy(alpha = 0.08f)

    /** A progress bar's track on the page: the ink at 12 %, so every accent's fill keeps 3:1 on every paper. */
    public val track: Color = fg.copy(alpha = 0.12f)

    /** A progress bar's track over a picture: the words' ink at 24 %. */
    public val trackOnPicture: Color = onScrim.copy(alpha = 0.24f)

    /** The page dots at rest, over a picture: the words' ink at 34 %. */
    public val dot: Color = onScrim.copy(alpha = 0.34f)

    /**
     * What TV focus lifts rich content onto (a release in the sources, a paper to choose, a field): the lighter
     * surface, the ink at 12 % in [surface2], opaque.
     */
    public val focusSurface: Color = opaque(ColorMath.blend(own.surface2, own.fg, FOCUS_SURFACE_INK))

    /**
     * The scheme for a stage (pictures, the TV hero, the player): this one on a dark paper, Ink with the same accent on
     * the light one. Hanji's `data-stage` scope.
     */
    public val stage: VelvetColorScheme
        get() = if (isDark) this else of(Paper.Ink, accentChoice)

    private fun soft(color: Int, amount: Double = ColorMath.ACCENT_SOFT): Color =
        opaque(ColorMath.blend(own.bg, color, amount))

    public companion object {
        private const val ON_SCRIM = 0xF4F2EF
        private const val FOCUS_SURFACE_INK = 0.12
        private const val OPAQUE = 0xFF shl 24

        /** Benign races at worst make one scheme twice; a scheme is immutable, so either copy is right. */
        private val made = arrayOfNulls<VelvetColorScheme>(Paper.entries.size * Accent.entries.size)

        /** The scheme for [paper] and [accent], made the first time it is asked for and kept. */
        public fun of(paper: Paper, accent: Accent): VelvetColorScheme {
            val slot = paper.ordinal * Accent.entries.size + accent.ordinal
            return made[slot] ?: VelvetColorScheme(paper, accent).also { made[slot] = it }
        }

        /** Velvet's default: Ink and Scarlet. */
        public val Default: VelvetColorScheme
            get() = of(Paper.Ink, Accent.Scarlet)

        private fun opaque(rgb: Int): Color = Color(rgb or OPAQUE)
    }
}
