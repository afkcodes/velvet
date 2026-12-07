package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SwitchSize
import codes.afk.velvet.core.designsystem.component.VelvetSwitch
import codes.afk.velvet.core.designsystem.hanji.RowGlyph
import codes.afk.velvet.core.designsystem.hanji.TvRowInks
import codes.afk.velvet.core.designsystem.hanji.rememberStillRowInks
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** `.ap-eyebrow`: 26 dp over a group's label by default, 12 dp from it to the group's first hairline. */
private val HeadTop = 26.dp
private val HeadBottom = 12.dp
private val Hairline = 1.dp

// Hanji's settings row (`.p50-set`, the mock's `.row`): 14 dp above and below, at least 56 tall for the thumb, 16 dp
// between its parts; its glyph 20 dp in the dim ink.
private val RowHeight = 56.dp
private val RowVertical = 14.dp
private val RowGap = 16.dp
private val RowGlyph = 20.dp

/** A row with a control under its label: the control stands 10 dp under the label. */
private val UnderLabel = 10.dp

// `.v`: 6 dp between a swatch and the value, the chevron 2 dp after it; a colour's swatch 14 dp with a hairline.
private val ValueGap = 6.dp
private val ChevronGap = 2.dp
private val ChevronSize = 16.dp
private val SwatchSize = 14.dp
private const val DETAIL_LINES = 3

/**
 * What stands over a group of rows (Hanji's settings list): [top] of space, then its label ([text], already uppercase)
 * in the dim ink, and 12 dp under it the hairline the group's first row stands under. With no [text] it is the space
 * and the hairline. Each row draws its own hairline under it, so a group needs no box around it and its rows can be the
 * items of a lazy list.
 */
@Composable
public fun GroupHead(text: String?, modifier: Modifier = Modifier, top: Dp = HeadTop) {
    val colors = VelvetTheme.colors
    Column(modifier.fillMaxWidth().padding(top = top).hairlineAt(colors.line, top = false)) {
        if (text != null) {
            BasicText(
                text,
                Modifier.padding(bottom = HeadBottom),
                style = VelvetTheme.type.groupLabel,
                color = { colors.fgDim },
                maxLines = 1,
            )
        }
    }
}

/**
 * One row of a group (Hanji's settings row): an optional [icon] in the dim ink, its [label] and an optional [detail]
 * under it, at its end what [trailing] puts there (a [GroupValue], a [GroupSwitch], a status pill), and a hairline
 * under it. [detailStyle] sets the detail in another style (a masked link in DM Mono). A row with [onClick] washes when
 * pressed and never moves ([rowPress]); [press] is told of its presses (a switch's knob stretches with them).
 *
 * A row with a control of its own under the label ([below]: a segmented choice) stands at the top of its height, the
 * control 10 dp under the label.
 */
@Composable
public fun GroupRow(
    label: String,
    modifier: Modifier = Modifier,
    icon: VelvetGlyph? = null,
    detail: String? = null,
    detailStyle: TextStyle? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    press: PressSource? = null,
    below: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val tap = if (onClick != null) Modifier.rowPress(onClick, onLongClick = onLongClick, source = press) else Modifier
    Row(
        modifier
            .fillMaxWidth()
            .hairlineAt(colors.line, top = false)
            .then(tap)
            .heightIn(min = RowHeight)
            .padding(vertical = RowVertical),
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        verticalAlignment = if (below != null) Alignment.Top else Alignment.CenterVertically,
    ) {
        if (icon != null) VelvetIcon(icon, null, Modifier.size(RowGlyph), tint = colors.fgDim)
        Column(Modifier.weight(1f)) {
            BasicText(label, style = type.rowTitle, color = { colors.fg })
            if (detail != null) {
                BasicText(detail, style = detailStyle ?: type.sub, color = { colors.fgDim }, maxLines = DETAIL_LINES)
            }
            if (below != null) {
                Spacer(Modifier.height(UnderLabel))
                below()
            }
        }
        trailing()
    }
}

/**
 * The end of a row that opens something or says something (the mock's `.v`): an optional colour's [swatch], the [value]
 * in the dim ink, and the chevron when the row leads somewhere. In a focusable TV row, pass its [inks]: the value and
 * the chevron then turn with its focus.
 */
@Composable
public fun GroupValue(
    value: String?,
    modifier: Modifier = Modifier,
    swatch: Color? = null,
    chevron: Boolean = true,
    inks: TvRowInks = rememberStillRowInks(),
) {
    val colors = VelvetTheme.colors
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(ChevronGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(ValueGap), verticalAlignment = Alignment.CenterVertically) {
            if (swatch != null) Swatch(swatch)
            if (!value.isNullOrEmpty()) {
                BasicText(value, style = VelvetTheme.type.meta, color = inks.dim, maxLines = 1)
            }
        }
        // The dim ink, not the quiet one: a glyph needs 3:1 on every surface a row stands on.
        if (chevron) RowGlyph(VelvetGlyph.ChevronRight, colors.fgDim, inks, Modifier.size(ChevronSize))
    }
}

/** A colour as a small round sample, held apart from what it stands on by a hairline. */
@Composable
public fun Swatch(color: Color, modifier: Modifier = Modifier) {
    val line = VelvetTheme.colors.line
    Spacer(
        modifier.size(SwatchSize).drawBehind {
            val stroke = Hairline.toPx()
            drawCircle(color)
            drawCircle(line, radius = size.minDimension / 2f - stroke / 2f, style = Stroke(stroke))
        }
    )
}

/** The switch at the end of a row, pressed with its row ([press]). */
@Composable
public fun GroupSwitch(on: Boolean, modifier: Modifier = Modifier, press: PressSource? = null) {
    VelvetSwitch(on, modifier, press, SwitchSize.Large)
}

/** A hairline across this, at its top or its foot, drawn with nothing allocated. */
public fun Modifier.hairlineAt(color: Color, top: Boolean): Modifier = drawBehind {
    val height = Hairline.toPx()
    drawRect(color, Offset(0f, if (top) 0f else size.height - height), Size(size.width, height))
}
