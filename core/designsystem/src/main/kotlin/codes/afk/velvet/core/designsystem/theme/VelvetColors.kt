package codes.afk.velvet.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Velvet's colour tokens, Uta's (ADR 0015): the [page] is Ink, text is Bone in four strengths, the navigation chrome
 * keeps its own warmer [chrome] text, and the one action is Bone with near-black text. The only colour that comes from
 * a title's artwork is the light of the Home room (`Room`), never a token.
 *
 * Text roles are [fg] (primary), [fg2] (secondary), [fg3] (tertiary: meta, "See all", hints) and [fg4] (rules and
 * tracks, never text). [fg], [fg2] and [fg3] pass 4.5:1 on the page and on cards.
 */
public object VelvetColors {
    /** Ink: every screen background, and the colour of every shade over artwork. */
    public val page: Color = Color(0xFF0C0D0F)

    /** Cards, fields, grouped lists, skeletons, and art that has not loaded. */
    public val card: Color = Color(0xFF1C1D20)

    private val bone = Color(0xFFF5F3EE)

    /** Primary text, and the fill of the one primary button. */
    public val fg: Color = bone

    /** Secondary text: a hero's kicker and meta line, badges. */
    public val fg2: Color = bone.copy(alpha = 0.72f)

    /** Tertiary text: what is under a card, "See all". */
    public val fg3: Color = bone.copy(alpha = 0.55f)

    /** Faint Bone for rules, never for text. */
    public val fg4: Color = bone.copy(alpha = 0.25f)

    /** Text and icons of the floating navigation (the tab bar and the glass buttons): a warmer Bone. */
    public val chrome: Color = Color(0xFFF3EEE5)

    /** Inactive tabs. */
    public val chrome2: Color = chrome.copy(alpha = 0.52f)

    /** The pill behind the current tab, and a glass button while it is pressed. */
    public val chromeOn: Color = chrome.copy(alpha = 0.10f)

    /** A control set into glass that is already frost (the segments on a sheet or a panel): the chrome at 6 %. */
    public val chromeInlay: Color = chrome.copy(alpha = 0.06f)

    /** The chosen segment on a sheet or a panel: the chrome at 12 %, so it reads over [chromeInlay]. */
    public val chromeOnGlass: Color = chrome.copy(alpha = 0.12f)

    /** Hairlines between rows, and the edge of a card's picture. */
    public val line: Color = Color.White.copy(alpha = 0.08f)

    /** The hairline between the rows of a list on a sheet (the sources). */
    public val rule: Color = Color.White.copy(alpha = 0.06f)

    /** A card lifted off a sheet (the release Play picks), and its rim. */
    public val lift: Color = chrome.copy(alpha = 0.07f)
    public val liftRim: Color = chrome.copy(alpha = 0.08f)

    /** The primary button: Bone, with near-black text ([onAction]). */
    public val action: Color = bone

    /** Text and icons on [action] and on any other light fill. */
    public val onAction: Color = Color(0xFF141414)

    /** Secondary buttons and square icon buttons. */
    public val secondary: Color = bone.copy(alpha = 0.14f)

    /** Pills and fact chips at rest. */
    public val pill: Color = bone.copy(alpha = 0.10f)

    /** The inner outline of a quality badge. */
    public val badgeLine: Color = bone.copy(alpha = 0.36f)

    /** The track of a progress bar over artwork. */
    public val track: Color = bone.copy(alpha = 0.30f)

    /** Round icon buttons over video. */
    public val overArt: Color = page.copy(alpha = 0.6f)

    /** A dark title logo drawn as a light silhouette, as the mock's `brightness(0) invert(1)` does. */
    public val silhouette: Color = Color.White

    /** Instant, or connected. */
    public val ok: Color = Color(0xFF6FD39A)

    /** Not cached. */
    public val warn: Color = Color(0xFFF2BF5E)

    /** The shadow under a focused TV control: black at 55 %. */
    public val shadow: Color = Color.Black.copy(alpha = 0.55f)

    /** A still block where something will land, on the phone (`.sk`): Bone at 7 %. Nothing moves on it. */
    public val placeholder: Color = bone.copy(alpha = 0.07f)

    /** The quiet card a group of rows stands on (`.cardset`): white at 4.5 %, with a [groupRim]. */
    public val group: Color = Color.White.copy(alpha = 0.045f)

    /** The hairline just inside a [group] card's edge: white at 5 %. */
    public val groupRim: Color = Color.White.copy(alpha = 0.05f)

    /** The track of a switch that is off, on the phone (`.tog`): white at 16 %. */
    public val switchOff: Color = Color.White.copy(alpha = 0.16f)

    /** The thumb of a switch that is off, on the phone: Bone at 85 %. */
    public val switchThumbOff: Color = bone.copy(alpha = 0.85f)

    /** The warm light at the top of a browsing page (`.glow`): at its middle. */
    public val glow: Color = Color(red = 120, green = 96, blue = 70).copy(alpha = 0.32f)

    // ---- Subtitles: the inks the viewer can choose (the subtitle style page), each light enough to read over a dark
    // edge and over a bright picture with its shadow.

    /** White, the default: Bone, as the mock's swatch is. */
    public val subtitleWhite: Color = bone

    /** A warmer white, softer on a dark room's eyes. */
    public val subtitleWarmWhite: Color = Color(0xFFF4E4C4)

    /** The classic subtitle yellow, softened. */
    public val subtitleYellow: Color = Color(0xFFF3D84A)

    public val subtitleCyan: Color = Color(0xFF7BDDEB)

    public val subtitleGreen: Color = Color(0xFF8BE296)

    /** What keeps the words readable: their shadow, their outline and their box (at the chosen darkness). */
    public val subtitleEdge: Color = Color.Black

    /** The ring that holds a colour's swatch apart from the card (`.sw`): black at 30 %. */
    public val swatchRing: Color = Color.Black.copy(alpha = 0.3f)
}
