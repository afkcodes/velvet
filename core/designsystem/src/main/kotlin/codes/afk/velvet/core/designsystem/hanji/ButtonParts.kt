package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetType

/** Which of Hanji's buttons (ADR 0020, `.hj-btn`). */
public enum class ButtonKind {
    /** Hanji's ink button, the one action a page is about (Play, Resume): the ink's fill, the ground's words. */
    Primary,

    /** Everything else on the page: the ink at 8 %. */
    Secondary,

    /**
     * A control over a picture or the film (`.hj-btn.over`): it carries its own dark, the scrim at 60 %, and a
     * hairline.
     */
    Over,
}

/** Hanji's three button sizes: [height], the words' [padding] at each end, the [gap] after a glyph and the [glyph]. */
public enum class ButtonSize(
    internal val height: Dp,
    internal val padding: Dp,
    internal val gap: Dp,
    internal val glyph: Dp,
) {
    /** 34 tall (`.hj-btn.sm`). */
    Small(height = 34.dp, padding = 14.dp, gap = 6.dp, glyph = 18.dp),

    /** 44 tall, Hanji's default and every TV button. */
    Regular(height = 44.dp, padding = 20.dp, gap = 8.dp, glyph = 20.dp),

    /** 52 tall (`.hj-btn.lg`): the phone's Play. */
    Large(height = 52.dp, padding = 26.dp, gap = 8.dp, glyph = 22.dp),
}

/**
 * Hanji's two segmented controls (`.hj-seg`), each measured for the [phone] and for the [tv]. The phone's are taller
 * than the mocks' at the owner's word (2026-12-07, ADR 0020: "segmentcontrol height is also too less in sheets and
 * other places"), for the thumb; the TV keeps the TV mocks' (`tv-series`, `tv-sources`), where nothing is touched.
 */
public enum class SegmentsSize(internal val phone: SegmentsMeasure, internal val tv: SegmentsMeasure) {
    /**
     * The page's choice (All / Movies / Series): phone 46 tall, 4 in, 16 beside each word, each at least a finger's 48
     * across; TV Hanji's 40, 4, 14.
     */
    Regular(
        phone = SegmentsMeasure(46.dp, inset = 4.dp, padding = 16.dp, least = MinimumTouchTarget),
        tv = SegmentsMeasure(40.dp, 4.dp, 14.dp),
    ),

    /**
     * In a sheet or beside a heading (the resolutions, the seasons): phone 40 tall, 4 in, 14 beside each word, each at
     * least 48 across; TV Hanji's `.sm`, 32, 3, 11.
     */
    Small(
        phone = SegmentsMeasure(40.dp, inset = 4.dp, padding = 14.dp, least = MinimumTouchTarget),
        tv = SegmentsMeasure(32.dp, 3.dp, 11.dp),
    ),
}

/**
 * A segmented control's measures: the capsule [height] tall, the chosen one's fill [inset] in from it on every side (so
 * its radius is half its own height and its curve follows the capsule's), [padding] beside each word, and each segment
 * at least [least] wide.
 */
@Immutable internal data class SegmentsMeasure(val height: Dp, val inset: Dp, val padding: Dp, val least: Dp = 0.dp)

/** A segmented control's words at [size]. */
internal fun SegmentsSize.label(type: VelvetType): TextStyle =
    when (this) {
        SegmentsSize.Regular -> type.segment
        SegmentsSize.Small -> type.segmentSmall
    }

/** A segmented control's words at [size] where the usual ones do not fit their room at a large font. */
internal fun SegmentsSize.smallerLabel(type: VelvetType): TextStyle =
    when (this) {
        SegmentsSize.Regular -> type.segmentSmall
        SegmentsSize.Small -> type.segmentTight
    }

/** A button's fill at rest. */
internal fun ButtonKind.fill(colors: VelvetColorScheme): Color =
    when (this) {
        ButtonKind.Primary -> colors.fg
        ButtonKind.Secondary -> colors.secondary
        ButtonKind.Over -> colors.over
    }

/** A button's hairline at rest: only over a picture. */
internal fun ButtonKind.line(colors: VelvetColorScheme): Color =
    if (this == ButtonKind.Over) colors.overLine else Color.Transparent

/** A button's words and glyph at rest. */
internal fun ButtonKind.ink(colors: VelvetColorScheme): Color =
    when (this) {
        ButtonKind.Primary -> colors.bg
        ButtonKind.Secondary -> colors.fg
        ButtonKind.Over -> colors.onScrim
    }

/** A button's label style at [size]. */
internal fun ButtonSize.label(type: VelvetType): TextStyle =
    when (this) {
        ButtonSize.Small -> type.buttonSmall
        ButtonSize.Regular -> type.button
        ButtonSize.Large -> type.buttonLarge
    }

/** A value after the label (`.hj-btn .val`): medium, and over a picture regular. */
private val ValueWeight = FontWeight(500)
private val OverValueWeight = FontWeight(400)

/** The value is the ink at 72 % (over a picture, whole: 72 % fell to 3.6:1 over a bright frame). */
internal const val VALUE_ALPHA = 0.72f

/** A pill's fill and, over a picture, its hairline, drawn behind it with nothing allocated. */
internal fun Modifier.pillFill(fill: Color, line: Color): Modifier = drawWithCache {
    val corner = CornerRadius(size.height / 2f)
    val half = HAIRLINE.toPx() / 2f
    val stroke = Stroke(HAIRLINE.toPx())
    onDrawBehind {
        drawRoundRect(fill, cornerRadius = corner)
        if (line.alpha > 0f) {
            drawRoundRect(
                line,
                topLeft = Offset(half, half),
                size = Size(size.width - 2 * half, size.height - 2 * half),
                cornerRadius = CornerRadius(corner.x - half),
                style = stroke,
            )
        }
    }
}

internal val HAIRLINE = 1.dp

/**
 * What is inside a pill button: an optional [icon], the [text] and an optional [value] after it ("S1 · E4", "English"),
 * in [ink] and, for the value, [valueInk]. The inks are read while drawing, so a TV button's words change colour with
 * its focus without composing again. [glyph] is the icon's ink: a TV button whose ink changes with focus passes the
 * focused ink in [focusedGlyph] and its [focus] so the two glyphs cross-fade, drawn at an alpha with no layer. While
 * [busy] (Play looking for a release) the spinner turns in the glyph's place, so the pill keeps its size.
 */
@Composable
internal fun PillContent(
    text: String,
    style: TextStyle,
    size: ButtonSize,
    ink: ColorProducer,
    modifier: Modifier = Modifier,
    icon: VelvetGlyph? = null,
    value: String? = null,
    valueInk: ColorProducer = ink,
    overPicture: Boolean = false,
    glyph: GlyphInk? = null,
    busy: Boolean = false,
) {
    Row(
        modifier.padding(horizontal = size.padding),
        horizontalArrangement = Arrangement.spacedBy(size.gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy && glyph != null) Spinner(size = size.glyph, color = glyph.rest)
        else if (icon != null && glyph != null) Glyph(icon, size.glyph, glyph)
        BasicText(text, style = style, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (value != null) {
            val valueStyle =
                remember(style, overPicture) {
                    style.copy(fontWeight = if (overPicture) OverValueWeight else ValueWeight)
                }
            BasicText(value, style = valueStyle, color = valueInk, maxLines = 1)
        }
    }
}

/** A glyph's ink: [rest], and where focus changes it, [focused] cross-faded in by [progress] (read while drawing). */
internal class GlyphInk(val rest: Color, val focused: Color = rest, val progress: (() -> Float)? = null)

/**
 * A glyph [size] across in its [ink] (the solid glyph when [active]). Where focus changes the ink, the glyph's own
 * cached picture is drawn twice, in each ink at alphas that follow focus: a picture drawn at an alpha needs no layer,
 * and nothing is made while focus moves.
 */
@Composable
internal fun Glyph(icon: VelvetGlyph, size: Dp, ink: GlyphInk, active: Boolean = false) {
    FadingGlyph(icon, ink, Modifier.size(size), active)
}

/** [Glyph], sized by [modifier]. */
@Composable
internal fun FadingGlyph(icon: VelvetGlyph, ink: GlyphInk, modifier: Modifier = Modifier, active: Boolean = false) {
    val progress = ink.progress
    if (progress == null || ink.rest == ink.focused) {
        VelvetIcon(icon, contentDescription = null, modifier = modifier, active = active, tint = ink.rest)
        return
    }
    val painter = rememberVectorPainter(icon.vector(active))
    val rest = remember(ink.rest) { ColorFilter.tint(ink.rest) }
    val focused = remember(ink.focused) { ColorFilter.tint(ink.focused) }
    Spacer(
        modifier.drawBehind {
            val shown = progress().coerceIn(0f, 1f)
            with(painter) {
                if (shown < 1f) draw(size, alpha = 1f - shown, colorFilter = rest)
                if (shown > 0f) draw(size, alpha = shown, colorFilter = focused)
            }
        }
    )
}
