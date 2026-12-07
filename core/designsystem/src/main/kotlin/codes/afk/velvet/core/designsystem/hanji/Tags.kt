package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val TagHeight = 20.dp
private val TagPadding = 6.dp
private val TagCorner = 6.dp

/** A tag's outline is its own ink at 38 % (`box-shadow: inset 0 0 0 1px color-mix(currentColor 38%)`). */
private const val TAG_LINE_ALPHA = 0.38f

/**
 * A quality tag (`.vv-tag`): the release's own words ("4K", "Dolby Vision") in DM Mono, uppercased, inside an outline
 * of their own [ink] at 38 %, 20 dp tall. Over a picture pass the scheme's `onScrim`.
 */
@Composable
public fun QualityTag(text: String, modifier: Modifier = Modifier, ink: Color = VelvetTheme.colors.fg) {
    val words = remember(ink) { ColorProducer { ink } }
    QualityTag(text, words, modifier)
}

/**
 * A quality tag whose [ink] is read while drawing: a TV row's, whose words turn white as focus comes, recomposing
 * nothing.
 */
@Composable
public fun QualityTag(text: String, ink: ColorProducer, modifier: Modifier = Modifier) {
    val words = remember(text) { text.uppercase() }
    Box(
        modifier.height(TagHeight).drawWithCache {
            val half = HAIRLINE.toPx() / 2f
            val stroke = Stroke(HAIRLINE.toPx())
            val corner = CornerRadius(TagCorner.toPx() - half)
            val outline = Size(size.width - 2 * half, size.height - 2 * half)
            onDrawBehind {
                val color = ink()
                drawRoundRect(
                    color.copy(alpha = color.alpha * TAG_LINE_ALPHA),
                    topLeft = Offset(half, half),
                    size = outline,
                    cornerRadius = corner,
                    style = stroke,
                )
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            words,
            Modifier.padding(horizontal = TagPadding),
            style = VelvetTheme.type.tag,
            color = ink,
            maxLines = 1,
        )
    }
}

/** What a status pill says (`.vv-st`); each keeps its own colour with every accent. */
public enum class Status {
    /** Ready to play: green, with a bolt. */
    Ready,

    /** Not ready yet, or something to know ("Downloads first"): blue. */
    Waiting,

    /** Something is off: amber. */
    Warning,
}

private val StatusHeight = 24.dp
private val StatusStart = 7.dp
private val StatusEnd = 9.dp
private val StatusGap = 5.dp
private val StatusGlyph = 14.dp

/**
 * A status pill (`.vv-st`): [text] on [status]'s soft tint in its readable ink, 24 dp tall, with [icon] before it (a
 * bolt when [Status.Ready]).
 */
@Composable
public fun StatusPill(
    text: String,
    status: Status,
    modifier: Modifier = Modifier,
    icon: VelvetGlyph? = if (status == Status.Ready) VelvetGlyph.Bolt else null,
) {
    val colors = VelvetTheme.colors
    val ink = status.ink(colors)
    Row(
        modifier
            .heightIn(min = StatusHeight)
            .pillFill(status.fill(colors), Color.Transparent)
            .padding(
                start = if (icon != null) StatusStart else StatusEnd,
                end = StatusEnd,
            ),
        horizontalArrangement = Arrangement.spacedBy(StatusGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) VelvetIcon(icon, contentDescription = null, modifier = Modifier.size(StatusGlyph), tint = ink)
        BasicText(text, style = VelvetTheme.type.status, color = { ink }, maxLines = 1)
    }
}

private fun Status.fill(colors: VelvetColorScheme): Color =
    when (this) {
        Status.Ready -> colors.successSoft
        Status.Waiting -> colors.infoSoft
        Status.Warning -> colors.warningSoft
    }

/** The status's readable ink: its words on its soft tint, and on the paper (a row's value, `GroupValue`'s `tone`). */
internal fun Status.ink(colors: VelvetColorScheme): Color =
    when (this) {
        Status.Ready -> colors.successText
        Status.Waiting -> colors.infoText
        Status.Warning -> colors.warningText
    }
