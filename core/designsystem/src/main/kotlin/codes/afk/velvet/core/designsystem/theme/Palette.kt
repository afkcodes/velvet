package codes.afk.velvet.core.designsystem.theme

/**
 * The ground Velvet is drawn on (ADR 0020), chosen in Settings: Hanji's two dark papers. [Ink], pure black, is the
 * default; [Charcoal] a soft black for a lit room. (The light one, Paper, was removed on 2026-12-08.) Pictures, the TV
 * hero and the player are dark on both.
 */
public enum class Paper {
    Ink,
    Charcoal,
}

/**
 * The one colour the viewer picks (ADR 0020): it marks TV focus, what is chosen and progress, nothing else. Each is
 * Hanji's [stop] for the dark papers, in the order the picker shows them. [Scarlet] is the default.
 */
public enum class Accent(internal val stop: Int) {
    Scarlet(stop = 0xFF5A52),
    Rose(stop = 0xF5789F),
    Ember(stop = 0xFF7A4D),
    Amber(stop = 0xF5C044),
    Lime(stop = 0xB8D94A),
    Moss(stop = 0x6FCF97),
    Teal(stop = 0x4FD1C5),
    Azure(stop = 0x62C4E8),
    Cobalt(stop = 0x7E9BFF),
    Iris(stop = 0x8E7BF0),
    Violet(stop = 0xC083E8),
    Mono(stop = 0xE8E6E2),
}

/** Hanji's status colours (`palette.ts`): no hues of their own, and the same with every accent. */
internal object StatusColors {
    val success = Accent.Moss.stop
    val warning = Accent.Amber.stop
    val info = Accent.Azure.stop
    const val DANGER = 0xFF6B5E

    /** A warning's soft tint takes a little more of it than the others (16 %), so amber still shows on the grounds. */
    const val WARNING_SOFT = 0.16
}

/** A paper's own colours (`palette.ts` `papers`), as Hanji derives them from its ground and its ink. */
internal class PaperColors(
    val bg: Int,
    val bgSoft: Int,
    val surface: Int,
    val surface2: Int,
    /** The hairline is white at this alpha, so it reads on every surface step. */
    val lineAlpha: Float,
    val fg: Int,
    val fgDim: Int,
    val fgMute: Int,
)

private const val WHITE = 0xFFFFFF
private const val INK_BG = 0x000000
private const val INK_FG = 0xF4F2EF
private const val CHARCOAL_BG = 0x111114
private const val CHARCOAL_FG = 0xF1EFEC

/** The grounds an accent's `-text` stop must read on: both papers. */
internal val Grounds = intArrayOf(CHARCOAL_BG, INK_BG)

/** [paper]'s colours, made as Hanji makes them (`palette.ts`): the same blends, the same values. */
internal fun paperColors(paper: Paper): PaperColors =
    when (paper) {
        Paper.Ink ->
            PaperColors(
                bg = INK_BG,
                bgSoft = ColorMath.blend(INK_BG, WHITE, amount = 0.03),
                surface = ColorMath.blend(INK_BG, WHITE, amount = 0.05),
                surface2 = ColorMath.blend(INK_BG, WHITE, amount = 0.08),
                lineAlpha = 0.08f,
                fg = INK_FG,
                fgDim = ColorMath.blend(INK_BG, INK_FG, amount = 0.72),
                fgMute = ColorMath.blend(INK_BG, INK_FG, amount = 0.45),
            )
        Paper.Charcoal ->
            PaperColors(
                bg = CHARCOAL_BG,
                bgSoft = ColorMath.blend(CHARCOAL_BG, WHITE, amount = 0.04),
                surface = ColorMath.blend(CHARCOAL_BG, WHITE, amount = 0.07),
                surface2 = ColorMath.blend(CHARCOAL_BG, WHITE, amount = 0.11),
                lineAlpha = 0.1f,
                fg = CHARCOAL_FG,
                fgDim = ColorMath.blend(CHARCOAL_BG, CHARCOAL_FG, amount = 0.74),
                fgMute = ColorMath.blend(CHARCOAL_BG, CHARCOAL_FG, amount = 0.48),
            )
    }

/** [color] as text (`css.ts` `textRamp`): nudged until it reads on both papers and on its [soft] tint there. */
internal fun textOf(color: Int, soft: Double = ColorMath.ACCENT_SOFT): Int = ColorMath.readable(color, Grounds, soft)
