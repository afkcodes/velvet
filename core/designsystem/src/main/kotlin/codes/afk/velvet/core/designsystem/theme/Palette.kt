package codes.afk.velvet.core.designsystem.theme

/**
 * The ground Velvet is drawn on (ADR 0020), chosen in Settings: Hanji's three papers. [Ink], pure black, is the
 * default; [Charcoal] a soft black for a lit room; [Paper] a warm white for the day. Pictures, the TV hero and the
 * player stay dark on every paper ([StageTheme]).
 */
public enum class Paper(internal val isDark: Boolean) {
    Ink(isDark = true),
    Charcoal(isDark = true),
    Paper(isDark = false),
}

/**
 * The one colour the viewer picks (ADR 0020): it marks the TV focus ring, what is chosen and progress, nothing else.
 * Each is Hanji's pair, a deeper [light] stop for the light paper and a lighter [dark] one for the dark papers, in the
 * order the picker shows them. [Scarlet] is the default.
 */
public enum class Accent(internal val light: Int, internal val dark: Int) {
    Scarlet(light = 0xB81F18, dark = 0xFF5A52),
    Rose(light = 0xC81E56, dark = 0xF5789F),
    Ember(light = 0xC4441A, dark = 0xFF7A4D),
    Amber(light = 0x9A6B00, dark = 0xF5C044),
    Lime(light = 0x5C7A00, dark = 0xB8D94A),
    Moss(light = 0x237A46, dark = 0x6FCF97),
    Teal(light = 0x0F7F76, dark = 0x4FD1C5),
    Azure(light = 0x0A6E93, dark = 0x62C4E8),
    Cobalt(light = 0x2848C9, dark = 0x7E9BFF),
    Iris(light = 0x5A45C9, dark = 0x8E7BF0),
    Violet(light = 0x8B33C4, dark = 0xC083E8),
    Mono(light = 0x2A2622, dark = 0xE8E6E2);

    /** This accent's stop on a dark or a light paper. */
    internal fun stop(dark: Boolean): Int = if (dark) this.dark else light
}

/** A pair of stops, as an accent is: Hanji's status colours borrow three accents' pairs. */
internal class Ramp(val light: Int, val dark: Int) {
    fun stop(dark: Boolean): Int = if (dark) this.dark else light
}

/** Hanji's status colours (`palette.ts`): no hues of their own, and the same with every accent. */
internal object StatusRamps {
    val success = Ramp(Accent.Moss.light, Accent.Moss.dark)
    val warning = Ramp(Accent.Amber.light, Accent.Amber.dark)
    val info = Ramp(Accent.Azure.light, Accent.Azure.dark)
    val danger = Ramp(light = 0xC4321F, dark = 0xFF6B5E)

    /** A warning's soft tint takes a little more of it than the others (16 %), so amber still shows on the grounds. */
    const val WARNING_SOFT = 0.16
}

/** A paper's own colours (`palette.ts` `papers`), as Hanji derives them from its ground and its ink. */
internal class PaperColors(
    val bg: Int,
    val bgSoft: Int,
    val surface: Int,
    val surface2: Int,
    /** The hairline is this ink at [lineAlpha], so it reads on every surface step. */
    val lineInk: Int,
    val lineAlpha: Float,
    val fg: Int,
    val fgDim: Int,
    val fgMute: Int,
)

private const val WHITE = 0xFFFFFF
private const val BLACK = 0x000000
private const val INK_BG = 0x000000
private const val INK_FG = 0xF4F2EF
private const val CHARCOAL_BG = 0x111114
private const val CHARCOAL_FG = 0xF1EFEC
private const val PAPER_BG = 0xF0ECE3
private const val PAPER_FG = 0x16130F

/** The grounds an accent's `-text` stop must read on: the light paper, and both dark ones. */
internal val LightGrounds = intArrayOf(PAPER_BG)
internal val DarkGrounds = intArrayOf(CHARCOAL_BG, INK_BG)

/** [paper]'s colours, made as Hanji makes them (`palette.ts`): the same blends, the same values. */
internal fun paperColors(paper: Paper): PaperColors =
    when (paper) {
        Paper.Ink ->
            PaperColors(
                bg = INK_BG,
                bgSoft = ColorMath.blend(INK_BG, WHITE, amount = 0.03),
                surface = ColorMath.blend(INK_BG, WHITE, amount = 0.05),
                surface2 = ColorMath.blend(INK_BG, WHITE, amount = 0.08),
                lineInk = WHITE,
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
                lineInk = WHITE,
                lineAlpha = 0.1f,
                fg = CHARCOAL_FG,
                fgDim = ColorMath.blend(CHARCOAL_BG, CHARCOAL_FG, amount = 0.74),
                fgMute = ColorMath.blend(CHARCOAL_BG, CHARCOAL_FG, amount = 0.48),
            )
        Paper.Paper ->
            PaperColors(
                bg = PAPER_BG,
                bgSoft = ColorMath.blend(PAPER_BG, WHITE, amount = 0.45),
                surface = ColorMath.blend(PAPER_BG, WHITE, amount = 0.75),
                surface2 = WHITE,
                lineInk = BLACK,
                lineAlpha = 0.1f,
                fg = PAPER_FG,
                fgDim = ColorMath.blend(PAPER_BG, PAPER_FG, amount = 0.68),
                // .50, not .42: Hanji's contrast linter's first catch (3.30:1 against a 3:1 floor).
                fgMute = ColorMath.blend(PAPER_BG, PAPER_FG, amount = 0.5),
            )
    }

/** A pair as text (`css.ts` `textRamp`): the stop for [dark] grounds, nudged until it reads there and on its tint. */
internal fun Ramp.text(dark: Boolean, soft: Double = ColorMath.ACCENT_SOFT): Int =
    ColorMath.readable(stop(dark), if (dark) DarkGrounds else LightGrounds, soft)
