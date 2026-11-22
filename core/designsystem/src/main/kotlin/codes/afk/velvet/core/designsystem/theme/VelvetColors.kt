package codes.afk.velvet.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Velvet's colour tokens (design/DESIGN.md, "Visual system"): a projection room. True black ground, near-white text,
 * and one accent per title that comes from [TitleTint] rather than from here.
 *
 * Surfaces step from [ground] up through [s1]..[s4]. Text roles are [fg] (primary), [fg2] and [fg3] (secondary, never
 * below this for small text); [fg4] is decoration only and never carries text.
 */
public object VelvetColors {
    /** Every screen background. */
    public val ground: Color = Color(0xFF000000)

    /** Sheets. */
    public val s1: Color = Color(0xFF0C0C0E)

    /** Focused rows and card placeholders. */
    public val s2: Color = Color(0xFF161619)

    /** Tracks. */
    public val s3: Color = Color(0xFF212125)

    /** Chips. */
    public val s4: Color = Color(0xFF2E2E33)

    /** Hairlines between rows. */
    public val line: Color = Color.White.copy(alpha = 0.09f)

    private val foreground = Color(0xFFF2F2F3)

    /** Primary text and the focused button fill. */
    public val fg: Color = foreground

    /** Secondary text. */
    public val fg2: Color = foreground.copy(alpha = 0.78f)

    /** Tertiary text: the dimmest a small text may be. */
    public val fg3: Color = foreground.copy(alpha = 0.64f)

    /** Decoration (separators between meta items); never text. */
    public val fg4: Color = foreground.copy(alpha = 0.2f)

    /** Cached, ready to play. */
    public val ready: Color = Color(0xFF5EE08F)

    /** Not cached, or may buffer. */
    public val warn: Color = Color(0xFFF3B450)

    /** Failed. */
    public val bad: Color = Color(0xFFFF7A7A)

    /** Stripes for not aired, credits and bitrate over the connection. */
    public val hatch: Color = Color.White.copy(alpha = 0.17f)

    /** Text and icons on a tinted or white fill, such as the primary button. */
    public val ink: Color = Color(0xFF0A0A0B)
}
