package codes.afk.velvet.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

/**
 * Hanji's type in Velvet (ADR 0020), number for number from the approved mocks (`docs/design/hanji/source`): Figtree
 * for words, DM Mono for data (quality tags, sizes, file names, times, counts). TV roles are the TV mocks' at 960 x 540
 * dp, phone roles the phone mocks' at 412 dp wide; a role that differs is chosen here once. Sizes, line heights and
 * tracking are the stylesheets' (tracking written in dp there, kept as a share of the size here); lines are laid out as
 * CSS lays them (`cut`), and a role whose line is shorter than the font's own takes `cssLineBox` where it is drawn.
 *
 * Roles carry no colour: a component gives its words the scheme's (`VelvetTheme.colors`), so one set of styles serves
 * every paper. Eyebrows and tags are uppercased by the caller, because a style cannot do it.
 */
@Immutable
public class VelvetType private constructor(formFactor: FormFactor) {
    private val tv = formFactor == FormFactor.Tv

    private fun <T> pick(tv: T, phone: T): T = if (this.tv) tv else phone

    /** "Velvet" in the top bar: 22 bold, -0.04 em. */
    public val brand: TextStyle = role(BOLD, 22f, spacingEm = -0.04f)

    /** A page's large title (Settings › Appearance on the phone): 34/38 bold, -0.5 dp. */
    public val display: TextStyle = role(BOLD, 34f, line = 38f, tracking = -0.5f)

    /** A sheet's or a panel's title ("Sources"): 22/26 bold, -0.3 dp. */
    public val title: TextStyle = role(BOLD, 22f, line = 26f, tracking = -0.3f)

    /** A section's title ("Continue watching", "Episodes"): 19/24 semibold, -0.2 dp. */
    public val heading: TextStyle = role(SEMI_BOLD, 19f, line = 24f, tracking = -0.2f)

    /** The player's title: TV 24/28 bold, -0.3 dp; phone 19/24 semibold, -0.2 dp. */
    public val playerTitle: TextStyle =
        pick(role(BOLD, 24f, line = 28f, tracking = -0.3f), role(SEMI_BOLD, 19f, line = 24f, tracking = -0.2f))

    /** Hanji's body: 15/20 medium (the phone's continue-watching title). */
    public val body: TextStyle = role(MEDIUM, 15f, line = 20f)

    /** A row's name in a list (Settings): 15/20, semibold on TV, medium on the phone. */
    public val rowTitle: TextStyle = role(pick(SEMI_BOLD, MEDIUM), 15f, line = 20f)

    /** A title's story: TV 14/20, phone 15/22, regular. */
    public val story: TextStyle = pick(role(REGULAR, 14f, line = 20f), role(REGULAR, 15f, line = 22f))

    /** A hero's facts line ("2026 · 2 h 55 min · Documentary"): TV 14/18, phone 13.5/18, medium. */
    public val meta: TextStyle = pick(role(MEDIUM, 14f, line = 18f), role(MEDIUM, 13.5f, line = 18f))

    /** The title under a card: TV 14/18 semibold, phone 14/19 medium. */
    public val cardTitle: TextStyle = pick(role(SEMI_BOLD, 14f, line = 18f), role(MEDIUM, 14f, line = 19f))

    /** Hanji's sub: a card's second line, notes, the resume line: 12.5/17. */
    public val sub: TextStyle = role(REGULAR, 12.5f, line = 17f)

    /** The line under a sheet's or a panel's title ("Twice Born · 6 found"): 13/18. */
    public val caption: TextStyle = role(REGULAR, 13f, line = 18f)

    /**
     * The label over a group of settings or choices (`.ap-eyebrow`, "PAPER"): 10.5/12 semibold, +1.6 dp, uppercased, on
     * both form factors.
     */
    public val groupLabel: TextStyle = role(SEMI_BOLD, 10.5f, line = 12f, tracking = 1.6f)

    /** A page's one message (Hanji's empty state, `.hj-empty h4`): 17/22 semibold, -0.015 em. */
    public val messageTitle: TextStyle = role(SEMI_BOLD, 17f, line = 22f, spacingEm = -0.015f)

    /** The sentence under it (`.hj-empty p`): 13.5, lines of 1.5. */
    public val message: TextStyle = role(REGULAR, 13.5f, lineEm = 1.5f)

    /** What is typed in a field (`.hj-field input`): 15 medium. */
    public val field: TextStyle = role(MEDIUM, 15f)

    /** A field's words while it is empty (`::placeholder`): 15 regular. */
    public val placeholder: TextStyle = role(REGULAR, 15f)

    /** A passphrase hidden as dots: 18, spaced 2 dp, so each dot reads as one. */
    public val secret: TextStyle = role(REGULAR, 18f, tracking = 2f)

    /** A hero's eyebrow ("#1 in Popular movies"): TV 11/14, phone 10.5/12, semibold, +1.6 dp, uppercased. */
    public val eyebrow: TextStyle =
        pick(role(SEMI_BOLD, 11f, line = 14f, tracking = 1.6f), role(SEMI_BOLD, 10.5f, line = 12f, tracking = 1.6f))

    /** Hanji's eyebrow, over a row of sources ("Playing now", "Play picks"): 10/12 semibold, +1.6 dp, uppercased. */
    public val smallEyebrow: TextStyle = role(SEMI_BOLD, 10f, line = 12f, tracking = 1.6f)

    /** A button's label: 15 semibold, -0.01 em. */
    public val button: TextStyle = role(SEMI_BOLD, 15f, spacingEm = -0.01f)

    /** A large button's label (the phone's Play): 16 semibold, -0.01 em. */
    public val buttonLarge: TextStyle = role(SEMI_BOLD, 16f, spacingEm = -0.01f)

    /** A small button's label: 13.5 semibold, -0.01 em. */
    public val buttonSmall: TextStyle = role(SEMI_BOLD, 13.5f, spacingEm = -0.01f)

    /** A tab: TV's top bar 15 semibold; the phone's tab bar 10.5/12 semibold, +0.2 dp. */
    public val tab: TextStyle = pick(role(SEMI_BOLD, 15f), role(SEMI_BOLD, 10.5f, line = 12f, tracking = 0.2f))

    /** A segment of a segmented choice: 13 semibold. */
    public val segment: TextStyle = role(SEMI_BOLD, 13f)

    /** A small segmented choice's segment: 12 semibold. */
    public val segmentSmall: TextStyle = role(SEMI_BOLD, 12f)

    /**
     * A small segment whose words would not fit its room at a large font (the phone's sources, six resolutions at 200
     * %): 10.5 semibold.
     */
    public val segmentTight: TextStyle = role(SEMI_BOLD, 10.5f)

    /** An inline action in the accent's words ("See all"): 13.5 semibold. */
    public val action: TextStyle = role(SEMI_BOLD, 13.5f)

    /** A status pill's word ("Ready"): 12 semibold. */
    public val status: TextStyle = role(SEMI_BOLD, 12f)

    /** A colour's name in the accent picker: TV 11.5, phone 11, semibold. */
    public val label: TextStyle = role(SEMI_BOLD, pick(11.5f, 11f))

    /** A choice card's name ("Charcoal"): 15 semibold, -0.015 em. */
    public val choiceTitle: TextStyle = role(SEMI_BOLD, 15f, spacingEm = -0.015f)

    /** What a choice card says under its name ("Soft black · a lit room"): DM Mono 10.5, lines of 1.35, +0.01 em. */
    public val choiceDetail: TextStyle = role(MEDIUM, 10.5f, lineEm = 1.35f, spacingEm = 0.01f, family = DmMono)

    /** A quality tag ("4K", "Dolby Vision"): DM Mono 10.5 medium, +0.3 dp, uppercased. */
    public val tag: TextStyle = role(MEDIUM, 10.5f, tracking = 0.3f, family = DmMono)

    /** Hanji's mono: a count beside a heading, a size in a line: DM Mono 12.5/17 medium, +0.2 dp. */
    public val mono: TextStyle = role(MEDIUM, 12.5f, line = 17f, tracking = 0.2f, family = DmMono)

    /** The player's times ("38:12"): DM Mono medium, +0.2 dp, on lines of 17 (`.vv-time`); TV 13, phone 12.5. */
    public val time: TextStyle =
        pick(
            role(MEDIUM, 13f, line = 17f, tracking = 0.2f, family = DmMono),
            role(MEDIUM, 12.5f, line = 17f, tracking = 0.2f, family = DmMono),
        )

    /** The chapter over the seek bar ("Chapter 6"): 13/18 semibold. */
    public val chapter: TextStyle = role(SEMI_BOLD, 13f, line = 18f)

    /** How many chapters there are, after the chapter ("of 12"): 13/18 regular. */
    public val chapterCount: TextStyle = role(REGULAR, 13f, line = 18f)

    /**
     * What plays, in formats, under the phone player's title ("2160P · DOLBY VISION · ATMOS"): DM Mono 12/16 medium,
     * +0.3 dp, uppercased by the caller; held upright 11.5/16 ([playerFormatsUpright]).
     */
    public val playerFormats: TextStyle = role(MEDIUM, 12f, line = 16f, tracking = 0.3f, family = DmMono)

    /** The same held upright: DM Mono 11.5/16 medium, +0.3 dp. */
    public val playerFormatsUpright: TextStyle = role(MEDIUM, 11.5f, line = 16f, tracking = 0.3f, family = DmMono)

    /** A pill of the phone player's (Subtitles, Audio, Speed): 14 semibold, -0.01 em. */
    public val playerButton: TextStyle = role(SEMI_BOLD, 14f, spacingEm = -0.01f)

    /** What such a pill is set to, after its name ("English", `.hj-btn.over .val`): 14 regular, -0.01 em. */
    public val playerButtonValue: TextStyle = role(REGULAR, 14f, spacingEm = -0.01f)

    /** A control of the phone player held upright, under its glyph ("Subtitles"): 11/13 semibold. */
    public val playerOption: TextStyle = role(SEMI_BOLD, 11f, line = 13f)

    /** What it is set to, under it ("English"): 11/13 medium. */
    public val playerOptionValue: TextStyle = role(MEDIUM, 11f, line = 13f)

    /** A release's size ("9.6 GB"): DM Mono 15/20 medium. */
    public val size: TextStyle = role(MEDIUM, 15f, line = 20f, family = DmMono)

    /** The unit after a release's size (`.size u`): DM Mono 12 medium. */
    public val sizeUnit: TextStyle = role(MEDIUM, 12f, family = DmMono)

    /** A release's file name: DM Mono 12/17, +0.1 dp. */
    public val fileName: TextStyle = role(REGULAR, 12f, line = 17f, tracking = 0.1f, family = DmMono)

    /** What is off about a release ("Not the real episode · 0:30 clip", `.warnline`): 12.5/17 semibold. */
    public val notice: TextStyle = role(SEMI_BOLD, 12.5f, line = 17f)

    /** What Play picks ("2160p · Dolby Vision · Atmos", `.pt-rel .what`): 15/20 semibold, -0.01 em. */
    public val release: TextStyle = role(SEMI_BOLD, 15f, line = 20f, spacingEm = -0.01f)

    /** A number that counts beside words (an episode's, the sources found): DM Mono 13/18 medium. */
    public val number: TextStyle = role(MEDIUM, 13f, line = 18f, family = DmMono)

    /** A fact's name in a title's facts (`.vv-facts dt`, "Director"): 13 medium. */
    public val factLabel: TextStyle = role(MEDIUM, 13f)

    /** A fact itself (`.vv-facts dd`, "Denis Villeneuve"): 14/19. */
    public val factValue: TextStyle = role(REGULAR, 14f, line = 19f)

    public companion object {
        private val tvType = VelvetType(FormFactor.Tv)
        private val phoneType = VelvetType(FormFactor.Phone)

        /** The roles of [formFactor], made once. */
        public fun of(formFactor: FormFactor): VelvetType =
            when (formFactor) {
                FormFactor.Tv -> tvType
                FormFactor.Phone -> phoneType
            }
    }
}

/**
 * A role as the stylesheet writes it: [line] and [tracking] in dp (CSS px), as a share of [size] so they follow the
 * viewer's font size; no [line] is CSS's `normal` (or [lineEm] where the stylesheet gives a ratio).
 */
private fun role(
    weight: Int,
    size: Float,
    line: Float? = null,
    tracking: Float = 0f,
    spacingEm: Float = tracking / size,
    lineEm: Float = line?.div(size) ?: NORMAL_LINE,
    family: FontFamily? = null,
): TextStyle =
    if (family == null) cut(weight, size, Color.Unspecified, spacing = spacingEm, lineHeight = lineEm)
    else cut(weight, size, Color.Unspecified, spacing = spacingEm, lineHeight = lineEm, family = family)

/** Hanji's type of the current form factor, provided by [VelvetTheme]. */
internal val LocalVelvetType = staticCompositionLocalOf { VelvetType.of(FormFactor.Tv) }
