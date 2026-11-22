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

private const val NORMAL = 100f
private const val SEMI_WIDE = 112.5f
private const val WIDE = 120f

/** One cut of the Mona Sans variable font: [weight] and [width] drive its `wght` and `wdth` axes. */
private fun monaSans(weight: Int, width: Float): FontFamily =
    FontFamily(
        Font(
            resId = R.font.mona_sans_vf,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
        )
    )

private fun cut(
    weight: Int,
    width: Float,
    size: Float,
    color: Color,
    spacing: Float = 0f,
    lineHeight: Float = 1.2f,
): TextStyle =
    TextStyle(
        color = color,
        fontSize = size.sp,
        fontFamily = monaSans(weight, width),
        fontWeight = FontWeight(weight),
        letterSpacing = spacing.em,
        lineHeight = lineHeight.em,
        fontFeatureSettings = "tnum",
    )

/**
 * Mona Sans (SIL OFL 1.1, bundled variable font) in Velvet's two cuts: wide for display, titles and labels, normal for
 * text. Every style uses tabular figures.
 *
 * Sizes come from the prototype: TV px at 1080p divided by two, phone px as dp. Eyebrow labels are set uppercase by the
 * caller (`text.uppercase()`), because a text style cannot do it.
 */
@Immutable
public class VelvetTypography internal constructor(formFactor: FormFactor) {
    private val tv = formFactor == FormFactor.Tv

    private fun pick(tv: Float, phone: Float): Float = if (this.tv) tv else phone

    /** Codes, tiers and page titles: wide, bold. */
    public val displayLarge: TextStyle =
        cut(700, WIDE, pick(52f, 40f), VelvetColors.fg, spacing = -0.025f, lineHeight = 1.0f)

    /** Smaller display text such as a tier. */
    public val displaySmall: TextStyle =
        cut(700, WIDE, pick(24f, 34f), VelvetColors.fg, spacing = -0.02f, lineHeight = 1.05f)

    /** Row headings and card titles. */
    public val titleLarge: TextStyle = cut(600, SEMI_WIDE, pick(17f, 20f), VelvetColors.fg, spacing = -0.005f)

    /** Secondary titles. */
    public val titleMedium: TextStyle = cut(600, SEMI_WIDE, pick(14f, 18f), VelvetColors.fg, spacing = -0.005f)

    /** Running text such as plot summaries. */
    public val body: TextStyle = cut(400, NORMAL, pick(13f, 15f), VelvetColors.fg2, lineHeight = 1.45f)

    /** Captions and card subtitles. */
    public val bodySmall: TextStyle = cut(400, NORMAL, pick(10f, 12.5f), VelvetColors.fg3, lineHeight = 1.3f)

    /** Eyebrows over rows and sections: wide, spaced, set uppercase by the caller. */
    public val label: TextStyle = cut(600, WIDE, pick(8.5f, 11f), VelvetColors.fg3, spacing = 0.1f, lineHeight = 1.0f)

    /** Numbers that lead: sizes, bitrates, timecodes. */
    public val dataLarge: TextStyle = cut(500, NORMAL, pick(15f, 18f), VelvetColors.fg, lineHeight = 1.1f)

    /** Numbers in dense lists. */
    public val dataSmall: TextStyle = cut(500, NORMAL, pick(11f, 13f), VelvetColors.fg, lineHeight = 1.1f)

    /** Labels on buttons; the colour comes from the button. */
    public val button: TextStyle =
        cut(if (tv) 650 else 600, NORMAL, pick(12.5f, 16f), VelvetColors.fg, lineHeight = 1.0f)

    /**
     * The detail after a button label ("1 h 38 min"). On TV it is the label's size, because an unfocused primary button
     * is a dimmed tint that only keeps 3:1 for large text; on the phone the tint is never dimmed.
     */
    public val buttonDetail: TextStyle = cut(500, NORMAL, pick(12.5f, 13f), VelvetColors.fg, lineHeight = 1.0f)

    /** The title under a wide card (continue watching, episodes). */
    public val cardTitle: TextStyle =
        cut(if (tv) 500 else 600, NORMAL, pick(11f, 14f), VelvetColors.fg, lineHeight = 1.2f)

    /** Navigation: the TV's top bar and the phone's bottom bar. The colour comes from the item (current or not). */
    public val navLabel: TextStyle = cut(500, SEMI_WIDE, pick(12.5f, 11.5f), VelvetColors.fg, lineHeight = 1.0f)

    /** Text typed into a field. */
    public val input: TextStyle = cut(500, NORMAL, pick(14f, 16f), VelvetColors.fg, lineHeight = 1.2f)

    /** The unit after a number ("9.8 GB"): 60% of the number's size, in fg3. */
    public val unit: SpanStyle = SpanStyle(fontSize = 0.6.em, color = VelvetColors.fg3)
}

/** The typography of the current form factor, provided by [VelvetTheme]. */
internal val LocalVelvetTypography = staticCompositionLocalOf { VelvetTypography(FormFactor.Tv) }
