package codes.afk.velvet.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import codes.afk.velvet.core.designsystem.R

/** The two layouts Velvet ships; every size that differs between them is chosen from this. */
public enum class FormFactor {
    /** 960 x 540 dp, D-pad first. */
    Tv,

    /** Touch first, 412 dp wide and up. */
    Phone,
}

internal const val REGULAR = 400
internal const val MEDIUM = 500
internal const val SEMI_BOLD = 600
internal const val BOLD = 700

/** Figtree (SIL OFL 1.1, bundled variable font): a rounded geometric sans, at the four weights Velvet uses. */
private val Figtree: FontFamily =
    FontFamily(
        listOf(REGULAR, MEDIUM, SEMI_BOLD, BOLD).map { weight ->
            Font(
                resId = R.font.figtree_vf,
                weight = FontWeight(weight),
                variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
            )
        }
    )

/** DM Mono (SIL OFL 1.1) Regular: release names only. */
internal val DmMono: FontFamily = FontFamily(Font(R.font.dm_mono_regular, FontWeight.Normal))

internal fun cut(
    weight: Int,
    size: Float,
    color: Color,
    spacing: Float = 0f,
    lineHeight: Float = 1.2f,
    family: FontFamily = Figtree,
): TextStyle =
    TextStyle(
        color = color,
        fontSize = size.sp,
        fontFamily = family,
        fontWeight = FontWeight(weight),
        letterSpacing = spacing.em,
        lineHeight = lineHeight.em,
        // As CSS lays a line out: the line is its full height, the glyphs centred in it (half-leading above and below).
        lineHeightStyle = CssLines,
        fontFeatureSettings = "tnum",
    )

private val CssLines = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/** CSS's `line-height: normal` for Figtree: its ascent and descent, 0.95 + 0.25 em. */
internal const val NORMAL_LINE = 1.2f

/**
 * Figtree in Velvet's type roles: sizes are in dp (sp), so a role that differs between phone and TV is chosen once,
 * here. Every style uses tabular figures. Eyebrows are set uppercase by the caller (`text.uppercase()`), because a text
 * style cannot do it.
 */
@Immutable
public class VelvetTypography internal constructor(formFactor: FormFactor) {
    private val tv = formFactor == FormFactor.Tv

    private fun pick(tv: Float, phone: Float): Float = if (this.tv) tv else phone

    /** The title of a page ("Library", "Settings"). */
    public val pageTitle: TextStyle =
        cut(SEMI_BOLD, pick(28f, 34f), VelvetColors.fg, spacing = -0.035f, lineHeight = 1.1f)

    /** The brand in the top bar. */
    public val brand: TextStyle = cut(SEMI_BOLD, pick(20f, 21f), VelvetColors.fg, spacing = -0.03f, lineHeight = 1.0f)

    /** A section heading ("Continue Watching"): on the phone 22/26 bold, -0.3 dp. */
    public val sectionTitle: TextStyle =
        if (tv) cut(SEMI_BOLD, 15f, VelvetColors.fg, spacing = -0.02f, lineHeight = 1.3f)
        else cut(BOLD, 22f, VelvetColors.fg, spacing = -0.3f / 22f, lineHeight = 26f / 22f)

    /** "See all" beside a section heading: 14 medium, tertiary. */
    public val seeAll: TextStyle = cut(MEDIUM, 14f, VelvetColors.fg3, lineHeight = NORMAL_LINE)

    /** The title under a card, and titles inside lists: on the phone 14/18 medium. */
    public val cardTitle: TextStyle =
        if (tv) cut(SEMI_BOLD, 14f, VelvetColors.fg, spacing = -0.01f, lineHeight = 1.33f)
        else cut(MEDIUM, 14f, VelvetColors.fg, spacing = -0.01f, lineHeight = 18f / 14f)

    /** Running text such as plot summaries. */
    public val body: TextStyle = cut(REGULAR, pick(14.5f, 15f), VelvetColors.fg2, lineHeight = 1.5f)

    /** Meta under a card ("S3, E4 · 18 min left") and captions: on the phone 12.5/17, tertiary. */
    public val meta: TextStyle =
        if (tv) cut(REGULAR, 12.5f, VelvetColors.fg2, lineHeight = 1.3f)
        else cut(REGULAR, 12.5f, VelvetColors.fg3, lineHeight = 17f / 12.5f)

    /** The facts line of a hero ("2024 · 2 h 46 min · Sci-fi"). */
    public val facts: TextStyle = cut(REGULAR, pick(14f, 13.5f), VelvetColors.fg2, lineHeight = 1.3f)

    /** Eyebrows over titles and sections, the hero's kicker: 11/13 semibold, +0.1 em, set uppercase by the caller. */
    public val eyebrow: TextStyle = cut(SEMI_BOLD, 11f, VelvetColors.fg2, spacing = 0.1f, lineHeight = 13f / 11f)

    /** The title of a hero that has no logo. */
    public val heroTitle: TextStyle = cut(BOLD, 30f, VelvetColors.fg, spacing = -0.02f, lineHeight = 1.1f)

    /** A hero's meta line ("Sci-Fi · Adventure · 2024 · 2 h 46 min"): 14/18 medium, secondary. */
    public val heroMeta: TextStyle = cut(MEDIUM, 14f, VelvetColors.fg2, lineHeight = 18f / 14f)

    /** Labels on the primary button: on the phone 16 bold, -0.01 em. The colour comes from the button. */
    public val button: TextStyle =
        if (tv) cut(SEMI_BOLD, 15f, VelvetColors.fg, lineHeight = 1.0f)
        else cut(BOLD, 16f, VelvetColors.fg, spacing = -0.01f, lineHeight = NORMAL_LINE)

    /** Labels on secondary buttons. */
    public val buttonSecondary: TextStyle = cut(MEDIUM, 15f, VelvetColors.fg, lineHeight = 1.0f)

    /** The second line of a two-line button ("31 min left"). */
    public val buttonDetail: TextStyle = cut(MEDIUM, 12f, VelvetColors.fg, lineHeight = 1.0f)

    /** Labels of pills. */
    public val pill: TextStyle = cut(MEDIUM, 14f, VelvetColors.fg2, lineHeight = 1.0f)

    /** Labels under round icon buttons. */
    public val caption: TextStyle = cut(MEDIUM, 12f, VelvetColors.fg2, lineHeight = 1.0f)

    /** Navigation: the TV's top bar tabs and the label of the phone's current tab. The colour comes from the item. */
    public val navLabel: TextStyle = cut(MEDIUM, pick(15f, 13f), VelvetColors.fg, lineHeight = pick(1.0f, NORMAL_LINE))

    /** Quality badges ("4K", "Dolby Vision"), as the release names them: 10.5/19 bold, +0.03 em. */
    public val badge: TextStyle = cut(BOLD, 10.5f, VelvetColors.fg2, spacing = 0.03f, lineHeight = 19f / 10.5f)

    /** Release-fact chips. */
    public val chip: TextStyle = cut(SEMI_BOLD, 11f, VelvetColors.fg2, spacing = 0.02f, lineHeight = 1.0f)

    /** Text typed into a field. */
    public val input: TextStyle = cut(MEDIUM, pick(14f, 16f), VelvetColors.fg, lineHeight = 1.2f)

    /** The unit after a number ("9.8 GB"): 60 % of the number's size, in tertiary text. */
    public val unit: SpanStyle = SpanStyle(fontSize = 0.6.em, color = VelvetColors.fg3)

    /** Release names, and nothing else. */
    public val mono: TextStyle = cut(REGULAR, 12.5f, VelvetColors.fg, lineHeight = 1.3f, family = DmMono)

    // ---- A title's page and the sheets (the Title mock: `title.css`, `title-tv.css`; the long-press sheet,
    // `more.css`).

    /** A title's story: 15/22 medium, secondary (on TV 14/20). */
    public val overview: TextStyle =
        cut(MEDIUM, pick(14f, 15f), VelvetColors.fg2, lineHeight = pick(20f / 14f, 22f / 15f))

    /** A text button inline ("More"): 14 semibold. */
    public val link: TextStyle = cut(SEMI_BOLD, 14f, VelvetColors.fg, lineHeight = NORMAL_LINE)

    /** A fact's label ("Director") and its value ("Denis Villeneuve"): 13/18 medium, tertiary and secondary. */
    public val factLabel: TextStyle = cut(MEDIUM, 13f, VelvetColors.fg3, lineHeight = 18f / 13f)
    public val factValue: TextStyle = cut(MEDIUM, 13f, VelvetColors.fg2, lineHeight = 18f / 13f)

    /** The line under Play ("S2, E3 · 31 min left"): 12.5/16 medium, secondary (on TV 13). */
    public val resumeLine: TextStyle =
        cut(MEDIUM, pick(13f, 12.5f), VelvetColors.fg2, lineHeight = pick(1.2f, 16f / 12.5f))

    /** A segment of a glass switch (Season 2, 4K): 13 medium; the chosen one semibold. The colour is the switch's. */
    public val segment: TextStyle = cut(MEDIUM, 13f, VelvetColors.chrome2, lineHeight = NORMAL_LINE)

    /** An episode's title: 15/19 medium (on TV 13, one line under its still). */
    public val episodeTitle: TextStyle =
        cut(MEDIUM, pick(13f, 15f), VelvetColors.fg, lineHeight = pick(NORMAL_LINE, 19f / 15f))

    /** An episode's story under its title: 13/18, tertiary. */
    public val episodeOverview: TextStyle = cut(REGULAR, 13f, VelvetColors.fg3, lineHeight = 18f / 13f)

    /** The line under a sheet's title ("Dune: Part Two · 6 found"): 13/17 medium, tertiary. */
    public val sheetSubtitle: TextStyle = cut(MEDIUM, 13f, VelvetColors.fg3, lineHeight = 17f / 13f)

    /** A release's size ("78.9"): 15 semibold, then its unit in [sourceUnit]. */
    public val sourceSize: TextStyle = cut(SEMI_BOLD, 15f, VelvetColors.fg, lineHeight = NORMAL_LINE)

    /** The unit after a release's size ("GB"): 11.5 semibold, tertiary, a thin space after the number. */
    public val sourceUnit: SpanStyle =
        SpanStyle(fontSize = 11.5.sp, fontWeight = FontWeight(SEMI_BOLD), color = VelvetColors.fg3)

    /** A release's file name: DM Mono 11.5/16, tertiary (on TV 11/15). */
    public val releaseName: TextStyle =
        cut(REGULAR, pick(11f, 11.5f), VelvetColors.fg3, lineHeight = pick(15f / 11f, 16f / 11.5f), family = DmMono)

    /** Whether a release is ready ("Ready to play · RealDebrid"): 12.5/16 medium, secondary (on TV 12). */
    public val sourceStatus: TextStyle =
        cut(MEDIUM, pick(12f, 12.5f), VelvetColors.fg2, lineHeight = pick(1.2f, 16f / 12.5f))

    /** The small capitals over the pick ("Play picks this"): 10.5 semibold, +0.1 em, set uppercase by the caller. */
    public val smallEyebrow: TextStyle =
        cut(SEMI_BOLD, 10.5f, VelvetColors.fg2, spacing = 0.1f, lineHeight = NORMAL_LINE)

    /** The name at the head of a sheet: 18/22 bold, -0.2 dp. */
    public val sheetHeadTitle: TextStyle =
        cut(BOLD, 18f, VelvetColors.fg, spacing = -0.2f / 18f, lineHeight = 22f / 18f)

    /** The line under it: 13 medium, tertiary. */
    public val sheetHeadLine: TextStyle = cut(MEDIUM, 13f, VelvetColors.fg3, lineHeight = NORMAL_LINE)

    /** A sheet's action ("Mark this episode watched"): 15.5 medium. */
    public val sheetAction: TextStyle = cut(MEDIUM, 15.5f, VelvetColors.fg, lineHeight = NORMAL_LINE)

    /** What an action is about, at its end ("E4", "Remove"): 13.5 medium (the row's weight), tertiary. */
    public val sheetValue: TextStyle = cut(MEDIUM, 13.5f, VelvetColors.fg3, lineHeight = NORMAL_LINE)

    /** What a setting does, under its name on its sheet (`.sheet2 .sub`): 13.5/19 medium, tertiary. */
    public val sheetExplainer: TextStyle = cut(MEDIUM, 13.5f, VelvetColors.fg3, lineHeight = 19f / 13.5f)

    /** The name on a tile of art (a genre to browse, `.tile b`): 17 bold, -0.2 dp. */
    public val tileLabel: TextStyle = cut(BOLD, 17f, VelvetColors.fg, spacing = -0.2f / 17f, lineHeight = NORMAL_LINE)

    /** A word beside a choice's name ("Default", `.pick b em`): 10.5/18 semibold, secondary. */
    public val sheetTag: TextStyle = cut(SEMI_BOLD, 10.5f, VelvetColors.fg2, lineHeight = 18f / 10.5f)

    // The phone's browsing pages (Search, Library, Settings, See all, an add-on's page, Setup), from `pages.css` and
    // `more.css`. Lines without a line height in the mock are CSS's `normal`.

    /** The title of a browsing page (`.ptl`): 30/34 bold, -0.6 dp. */
    public val pageHeading: TextStyle = cut(BOLD, 30f, VelvetColors.fg, spacing = -0.6f / 30f, lineHeight = 34f / 30f)

    /** A heading inside a page ("Recent", "Did you mean"; `.sub2 h3`): 19/24 semibold. */
    public val subheading: TextStyle = cut(SEMI_BOLD, 19f, VelvetColors.fg, lineHeight = 24f / 19f)

    /** What is typed in a page's field, and its placeholder in [VelvetColors.fg3] (`.field .tx`): 15 medium. */
    public val field: TextStyle = cut(MEDIUM, 15f, VelvetColors.fg, lineHeight = NORMAL_LINE)

    /** A chip's label (`.chip`, `.chiprow button`): 14 medium, in the chrome's Bone. */
    public val chipLabel: TextStyle = cut(MEDIUM, 14f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** A small tag of frost (`.gives span`): 13 medium, in the chrome's Bone. */
    public val tagLabel: TextStyle = cut(MEDIUM, 13f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** A grouped row's name (`.srow .l`): 15/20 medium. */
    public val rowLabel: TextStyle = cut(MEDIUM, 15f, VelvetColors.fg, lineHeight = 20f / 15f)

    /** The line under a row's name (`.srow .d`): 12.5/17 medium, tertiary. */
    public val rowDetail: TextStyle = cut(MEDIUM, 12.5f, VelvetColors.fg3, lineHeight = 17f / 12.5f)

    /** A row's value at its end (`.srow .v`): 14 medium, tertiary. */
    public val rowValue: TextStyle = cut(MEDIUM, 14f, VelvetColors.fg3, lineHeight = NORMAL_LINE)

    /** The label over a group of rows (`.group h5`): 11 semibold, +0.1 em, tertiary, set uppercase by the caller. */
    public val groupLabel: TextStyle = cut(SEMI_BOLD, 11f, VelvetColors.fg3, spacing = 0.1f, lineHeight = NORMAL_LINE)

    /** A secondary line of 13.5 medium (`.sortbtn`, `.topres .m`, `.ahead .st`, `.meta2`): secondary text. */
    public val detail: TextStyle = cut(MEDIUM, 13.5f, VelvetColors.fg2, lineHeight = NORMAL_LINE)

    /** The title of a page's one message (`.empty h2`): 24/29 bold, -0.4 dp. */
    public val messageTitle: TextStyle = cut(BOLD, 24f, VelvetColors.fg, spacing = -0.4f / 24f, lineHeight = 29f / 24f)

    /** What a message or Setup says under its title (`.empty p`, `.setup p`): 15/22 medium, secondary. */
    public val lead: TextStyle = cut(MEDIUM, 15f, VelvetColors.fg2, lineHeight = 22f / 15f)

    /** "Nothing for …" (`.nores h2`): 22/27 bold, -0.3 dp. */
    public val noticeTitle: TextStyle = cut(BOLD, 22f, VelvetColors.fg, spacing = -0.3f / 22f, lineHeight = 27f / 22f)

    /** A paragraph in a page (`.nores p`, `.about2`): 14.5/21 medium, secondary. */
    public val paragraph: TextStyle = cut(MEDIUM, 14.5f, VelvetColors.fg2, lineHeight = 21f / 14.5f)

    /** The top result's title (`.topres h4`): 23/25 bold, -0.4 dp. */
    public val resultTitle: TextStyle = cut(BOLD, 23f, VelvetColors.fg, spacing = -0.4f / 23f, lineHeight = 25f / 23f)

    /** An add-on's name at the top of its page (`.ahead h1`): 26/30 bold, -0.5 dp. */
    public val addonTitle: TextStyle = cut(BOLD, 26f, VelvetColors.fg, spacing = -0.5f / 26f, lineHeight = 30f / 26f)

    /** The title under a poster of a grid (`.grid3 .card .t`): 13/17 medium, -0.01 em. */
    public val gridTitle: TextStyle = cut(MEDIUM, 13f, VelvetColors.fg, spacing = -0.01f, lineHeight = 17f / 13f)

    /** The line under it (`.grid3s .card .s`): 12/17, tertiary. */
    public val gridMeta: TextStyle = cut(REGULAR, 12f, VelvetColors.fg3, lineHeight = 17f / 12f)

    /** Small print (`.note`, `.okrow span`, `.foot`): 12.5 medium, tertiary. */
    public val note: TextStyle = cut(MEDIUM, 12.5f, VelvetColors.fg3, lineHeight = NORMAL_LINE)

    /** A strong short line (`.okrow b`): 14.5 semibold. */
    public val strong: TextStyle = cut(SEMI_BOLD, 14.5f, VelvetColors.fg, lineHeight = NORMAL_LINE)

    /** A button of words in a field (`.pastebtn`) and the action of a capsule (`.banner a`): 13.5 semibold. */
    public val inlineAction: TextStyle = cut(SEMI_BOLD, 13.5f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** A capsule of frost that says one thing (`.banner`): 13 medium, in the chrome's Bone. */
    public val banner: TextStyle = cut(MEDIUM, 13f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** A pill of frost with words (`.pill2`): 15 semibold, in the chrome's Bone. */
    public val glassPill: TextStyle = cut(SEMI_BOLD, 15f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** The tag on a poster (`.badge-new`, "NEW EP"): 10 bold, +0.02 em, on Bone. */
    public val posterTag: TextStyle = cut(BOLD, 10f, VelvetColors.onAction, spacing = 0.02f, lineHeight = 18f / 10f)

    /** A secret shown masked (`.mono`, an add-on's link): DM Mono 12, tertiary. */
    public val maskedLink: TextStyle = cut(REGULAR, 12f, VelvetColors.fg3, lineHeight = NORMAL_LINE, family = DmMono)

    /** A passphrase hidden as dots (`.pfield .dots`): 18, 2 dp apart, Bone. Shown, it is a [field]'s words. */
    public val hiddenSecret: TextStyle =
        cut(REGULAR, 18f, VelvetColors.fg, spacing = 2f / 18f, lineHeight = NORMAL_LINE)

    /** A page's closing note beside its glyph (`.note2`, what a backup cannot do): 13/19 medium, tertiary. */
    public val footnote: TextStyle = cut(MEDIUM, 13f, VelvetColors.fg3, lineHeight = 19f / 13f)

    /** The player's words on the phone, from its mock. */
    public val player: PlayerTypography = PlayerTypography()
}

/** The typography of the current form factor, provided by [VelvetTheme]. */
internal val LocalVelvetTypography = staticCompositionLocalOf { VelvetTypography(FormFactor.Tv) }
