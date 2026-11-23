package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SwitchSize
import codes.afk.velvet.core.designsystem.component.VelvetSwitch
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.mockHeight

// `.cardset`: radius 20, white 4.5 % with a 1 dp rim of white 5 % inside its edge.
private val CardShape = RoundedCornerShape(20.dp)
private val RimWidth = 1.dp

// `.group h5`: 4 dp in from the card, 8 dp over it.
private val LabelStart = 4.dp
private val LabelBottom = 8.dp

/** The label's line: 11 sp at the font's own 1.2. */
private val LabelLine = 13.2.dp

// `.srow`: at least 56 tall, 9 dp above and below, 16 dp in at the start and 14 at the end, 14 dp between its parts.
private val RowHeight = 56.dp
private val RowVertical = 9.dp
private val RowStart = 16.dp
private val RowEnd = 14.dp
private val RowGap = 14.dp
private val RowGlyph = 21.dp

/** `.srow + .srow::before`: the rule between rows starts under the words, 52 dp in, and is 1 dp. */
private val RuleStart = 52.dp
private val RuleHeight = 1.dp

// `.srow .v`: 6 dp between the dot and the value; the dot is 7 dp; the chevron 16 dp.
private val ValueGap = 6.dp
private val DotSize = 7.dp
private val ChevronSize = 16.dp
private const val DETAIL_LINES = 3

/**
 * What stands over a group's card (`.group`): [top] of space, then its label (`h5`, already uppercase) when there is
 * one, 8 dp over the card. The whole is the mock's height to a pixel ([mockHeight]); the label's 13.2 dp line would
 * round up on its own.
 */
@Composable
public fun GroupHead(text: String?, top: Dp, modifier: Modifier = Modifier) {
    val height = if (text == null) top else top + LabelLine + LabelBottom
    Box(modifier.mockHeight(height)) {
        if (text != null) {
            BasicText(
                text,
                Modifier.padding(start = LabelStart, top = top, bottom = LabelBottom),
                style = VelvetTheme.typography.groupLabel,
            )
        }
    }
}

/** The quiet card a group of rows stands on (`.cardset`). */
@Composable
public fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(VelvetColors.group, CardShape)
            .border(RimWidth, VelvetColors.groupRim, CardShape),
        content = content,
    )
}

/**
 * One row of a group (`.srow`): an [icon] in secondary Bone, its [label] and an optional [detail] under it, and at its
 * end what [trailing] puts there (a [GroupValue], a [GroupSwitch]). [ruled] draws the rule above it, for every row but
 * the first; [detailStyle] sets the detail in another style (a masked link in DM Mono). A row with [onClick] washes
 * when pressed, as Uta's rows do ([rowPress]); [press] is told of its presses (a switch's thumb widens with them).
 */
@Composable
public fun GroupRow(
    label: String,
    modifier: Modifier = Modifier,
    icon: RemixIcon? = null,
    detail: String? = null,
    detailStyle: TextStyle? = null,
    ruled: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    press: PressSource? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val typography = VelvetTheme.typography
    val tap =
        if (onClick != null) {
            Modifier.rowPress(onClick, onLongClick = onLongClick, contentInset = RowStart, source = press)
        } else {
            Modifier
        }
    Row(
        modifier
            .fillMaxWidth()
            .then(if (ruled) Modifier.rule() else Modifier)
            .then(tap)
            .heightIn(min = RowHeight)
            .padding(start = RowStart, end = RowEnd, top = RowVertical, bottom = RowVertical),
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) VelvetIcon(icon, null, Modifier.size(RowGlyph), tint = VelvetColors.fg2)
        Column(Modifier.weight(1f)) {
            BasicText(label, style = typography.rowLabel)
            if (detail != null) BasicText(detail, style = detailStyle ?: typography.rowDetail, maxLines = DETAIL_LINES)
        }
        trailing()
    }
}

/**
 * The end of a row that opens something or says something (`.srow .v`): an optional status [dot], the [value] in
 * tertiary words, and the chevron when the row leads somewhere.
 */
@Composable
public fun GroupValue(value: String?, modifier: Modifier = Modifier, dot: Color? = null, chevron: Boolean = true) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(ValueGap), verticalAlignment = Alignment.CenterVertically) {
            if (dot != null) Spacer(Modifier.size(DotSize).background(dot, VelvetShapes.circle))
            if (!value.isNullOrEmpty()) BasicText(value, style = VelvetTheme.typography.rowValue, maxLines = 1)
        }
        if (chevron) {
            // Tertiary, not the mock's 25 %: an icon needs 3:1 on the card.
            VelvetIcon(
                RemixIcon.ChevronRight,
                null,
                Modifier.padding(start = RowGap).size(ChevronSize),
                tint = VelvetColors.fg3,
            )
        }
    }
}

/** The switch at the end of a row (`.tog`), pressed with its row ([press]). */
@Composable
public fun GroupSwitch(on: Boolean, modifier: Modifier = Modifier, press: PressSource? = null) {
    VelvetSwitch(on, modifier, press, SwitchSize.Large)
}

private fun Modifier.rule(): Modifier = drawBehind {
    val start = RuleStart.toPx()
    drawRect(VelvetColors.rule, Offset(start, 0f), Size(size.width - start, RuleHeight.toPx()))
}
