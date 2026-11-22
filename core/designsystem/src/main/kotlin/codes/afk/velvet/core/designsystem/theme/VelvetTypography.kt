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

private const val REGULAR = 400
private const val MEDIUM = 500
private const val SEMI_BOLD = 600
private const val BOLD = 700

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
private val DmMono: FontFamily = FontFamily(Font(R.font.dm_mono_regular, FontWeight.Normal))

private fun cut(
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
private const val NORMAL_LINE = 1.2f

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
}

/** The typography of the current form factor, provided by [VelvetTheme]. */
internal val LocalVelvetTypography = staticCompositionLocalOf { VelvetTypography(FormFactor.Tv) }
