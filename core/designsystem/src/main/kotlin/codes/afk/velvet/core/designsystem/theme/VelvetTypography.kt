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

/** Figtree (SIL OFL 1.1, bundled variable font): a rounded geometric sans, at the three weights Velvet uses. */
private val Figtree: FontFamily =
    FontFamily(
        listOf(REGULAR, MEDIUM, SEMI_BOLD).map { weight ->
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
        fontFeatureSettings = "tnum",
    )

/**
 * DM Sans in the roles of the Marquee mockups (design/marquee): sizes are the mockup's CSS px, which are dp, so a role
 * that differs between phone and TV is chosen once, here. Every style uses tabular figures. Eyebrows are set uppercase
 * by the caller (`text.uppercase()`), because a text style cannot do it.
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

    /** A section heading ("Continue Watching"). */
    public val sectionTitle: TextStyle =
        cut(SEMI_BOLD, pick(15f, 20f), VelvetColors.fg, spacing = -0.02f, lineHeight = 1.3f)

    /** The title under a card, and titles inside lists. */
    public val cardTitle: TextStyle =
        cut(SEMI_BOLD, pick(14f, 15f), VelvetColors.fg, spacing = -0.01f, lineHeight = 1.33f)

    /** Running text such as plot summaries. */
    public val body: TextStyle = cut(REGULAR, pick(14.5f, 15f), VelvetColors.fg2, lineHeight = 1.5f)

    /** Meta under a card ("S3 · E4 · 18 min left") and captions. */
    public val meta: TextStyle = cut(REGULAR, 12.5f, VelvetColors.fg2, lineHeight = 1.3f)

    /** The facts line of a hero ("2024 · 2 h 46 min · Sci-fi"). */
    public val facts: TextStyle = cut(REGULAR, pick(14f, 13.5f), VelvetColors.fg2, lineHeight = 1.3f)

    /** Eyebrows over titles and sections: small, spaced, set uppercase by the caller. */
    public val eyebrow: TextStyle = cut(SEMI_BOLD, 11f, VelvetColors.fg2, spacing = 0.1f, lineHeight = 1.0f)

    /** Labels on the primary button. The colour comes from the button. */
    public val button: TextStyle = cut(SEMI_BOLD, pick(15f, 16f), VelvetColors.fg, lineHeight = 1.0f)

    /** Labels on secondary buttons. */
    public val buttonSecondary: TextStyle = cut(MEDIUM, 15f, VelvetColors.fg, lineHeight = 1.0f)

    /** The second line of a two-line button ("31 min left"). */
    public val buttonDetail: TextStyle = cut(MEDIUM, 12f, VelvetColors.fg, lineHeight = 1.0f)

    /** Labels of pills. */
    public val pill: TextStyle = cut(MEDIUM, 14f, VelvetColors.fg2, lineHeight = 1.0f)

    /** Labels under round icon buttons. */
    public val caption: TextStyle = cut(MEDIUM, 12f, VelvetColors.fg2, lineHeight = 1.0f)

    /** Navigation: the TV's top bar tabs and the phone's bottom bar labels. The colour comes from the item. */
    public val navLabel: TextStyle = cut(MEDIUM, pick(15f, 11f), VelvetColors.fg, lineHeight = 1.0f)

    /** Quality badges (4K, DOLBY VISION): set uppercase by the caller. */
    public val badge: TextStyle = cut(SEMI_BOLD, 10f, VelvetColors.fg2, spacing = 0.06f, lineHeight = 1.0f)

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
