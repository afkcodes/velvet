package codes.afk.velvet.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Velvet's colour tokens (design/DESIGN.md, "Marquee"): a graphite [page], cards and fields on [card], near-white text
 * in three strengths, and one white action. Nothing here comes from a title's artwork.
 *
 * Text roles are [fg] (primary), [fg2] (secondary) and [fg3] (tertiary: eyebrows, inactive navigation, hints). All
 * three pass 4.5:1 on the page and on cards, so small text never falls below AA.
 */
public object VelvetColors {
    /** Every screen background, and the colour of every shade over artwork. */
    public val page: Color = Color(0xFF0E0E10)

    /** Cards, fields, grouped lists and skeletons. */
    public val card: Color = Color(0xFF1B1B1E)

    private val foreground = Color(0xFFF5F5F7)

    /** Primary text, and the fill of the one primary button. */
    public val fg: Color = foreground

    /** Secondary text. */
    public val fg2: Color = foreground.copy(alpha = 0.68f)

    /** Tertiary text and icons. */
    public val fg3: Color = foreground.copy(alpha = 0.48f)

    /** Hairlines between rows and over the phone's bottom bar. */
    public val line: Color = Color.White.copy(alpha = 0.08f)

    /** The primary button: white, with page-coloured text ([onAction]). */
    public val action: Color = foreground

    /** Text and icons on [action] and on any other white fill. */
    public val onAction: Color = page

    /** Secondary buttons and square icon buttons. */
    public val secondary: Color = foreground.copy(alpha = 0.14f)

    /** Pills and fact chips at rest. */
    public val pill: Color = foreground.copy(alpha = 0.10f)

    /** The outline of a quality badge. */
    public val badgeLine: Color = foreground.copy(alpha = 0.38f)

    /** The track of a progress bar over artwork. */
    public val track: Color = Color.White.copy(alpha = 0.28f)

    /** Round icon buttons over artwork. */
    public val overArt: Color = page.copy(alpha = 0.6f)

    /** Instant, or connected. */
    public val ok: Color = Color(0xFF6FD39A)

    /** Not cached. */
    public val warn: Color = Color(0xFFF2BF5E)

    /** The shadow under a focused TV control: black at 55 %. */
    public val shadow: Color = Color.Black.copy(alpha = 0.55f)
}
