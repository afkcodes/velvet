package codes.afk.velvet.core.model

/** How big subtitles are drawn: [scale] times the player's base size (18 on the phone, 22 on TV). */
public enum class SubtitleSize(public val scale: Float) {
    Small(scale = 1.0f),
    Medium(scale = 1.2f),
    Large(scale = 1.45f),
    Huge(scale = 1.75f),
}

/** The colour of subtitle text. Styled subtitles (ASS/SSA) keep the colours their file gives them. */
public enum class SubtitleColor {
    White,
    WarmWhite,
    Yellow,
    Cyan,
    Green,
}

/** What keeps subtitle text readable over any picture. */
public enum class SubtitleEdge {
    /** A soft shadow under and around the letters. */
    Shadow,

    /** A dark line around each letter. */
    Outline,

    /** A dark box behind the text, as dark as [SubtitleStyle.boxDarkness]. */
    Box,
    None,
}

/** How dark the box behind subtitles is with [SubtitleEdge.Box]: [percent] of black. */
public enum class BoxDarkness(public val percent: Int) {
    Light(percent = 40),
    Medium(percent = 60),
    Dark(percent = 80),
}

/** Where subtitles rest on the screen when nothing is in their way. */
public enum class SubtitleHeight {
    Low,
    Standard,
    Raised,
}

/**
 * How the viewer wants subtitles to look, everywhere they are drawn: the player and the style page's preview. Styled
 * subtitles (ASS/SSA) keep their own look and placement; only [size] scales them.
 *
 * @property keepClearOfControls the text lifts above the player's bottom controls while they show.
 */
public data class SubtitleStyle(
    val size: SubtitleSize = SubtitleSize.Large,
    val color: SubtitleColor = SubtitleColor.White,
    val edge: SubtitleEdge = SubtitleEdge.Shadow,
    val boxDarkness: BoxDarkness = BoxDarkness.Medium,
    val height: SubtitleHeight = SubtitleHeight.Standard,
    val keepClearOfControls: Boolean = true,
)
