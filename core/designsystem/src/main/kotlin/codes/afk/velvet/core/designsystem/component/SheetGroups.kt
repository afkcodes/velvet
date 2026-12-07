package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

/**
 * A sheet's actions, for a [SheetContent.body] that shows them under something of its own (what a release is) or that
 * scrolls (the player's More, taller than the sheet in landscape). A row runs its action and leaves the sheet up: what
 * the action does with the sheet (lower it, show something else in its place) is its own to say.
 */
@Composable
public fun SheetActionGroup(actions: ImmutableList<SheetAction>, modifier: Modifier = Modifier) {
    SheetActionRows(actions, onAction = { it.onClick() }, modifier)
}

/** The actions straight on the sheet's glass, a hairline between rows from where the words start. */
@Composable
internal fun SheetActionRows(
    actions: ImmutableList<SheetAction>,
    onAction: (SheetAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        actions.forEachIndexed { index, action -> SheetRow(action, ruled = index > 0, onClick = { onAction(action) }) }
    }
}

@Composable
private fun SheetRow(action: SheetAction, ruled: Boolean, onClick: () -> Unit) {
    val type = VelvetTheme.typography
    val detail = action.detail
    Row(
        Modifier.fillMaxWidth()
            // With a line under its verb the row is as tall as a choice with its meaning, and grows with its words.
            .then(
                if (detail == null) Modifier.height(SheetDims.RowHeight) else Modifier.heightIn(SheetDims.PickMinHeight)
            )
            .then(if (ruled) Modifier.sheetRule(SheetDims.RowRuleStart) else Modifier)
            .rowPress(onClick, contentDescription = action.label, contentInset = SheetDims.RowSide)
            .padding(horizontal = SheetDims.RowSide)
            .then(if (detail == null) Modifier else Modifier.padding(vertical = SheetDims.PickPaddingVertical))
            .testTag("sheet:action:${action.label}"),
        horizontalArrangement = Arrangement.spacedBy(SheetDims.RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowGlyph(action)
        if (detail == null) {
            BasicText(
                action.label,
                Modifier.weight(1f),
                style = type.sheetAction,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Column(Modifier.weight(1f)) {
                BasicText(action.label, style = type.sheetAction)
                BasicText(
                    detail,
                    Modifier.padding(top = SheetDims.PickMeaningGap),
                    style = type.rowDetail.copy(color = SheetInk.quiet),
                )
            }
        }
        action.value?.let { BasicText(it, style = type.sheetValue.copy(color = SheetInk.quiet), maxLines = 1) }
    }
}

/**
 * An action's glyph. The outline at rest, as the mock draws every row, even for an icon that is a fact elsewhere (Mark
 * watched's check is solid on a watched episode but an outline here); the primary row (Play, a solid transport glyph)
 * keeps its solid.
 */
@Composable
private fun RowGlyph(action: SheetAction) {
    val tint = if (action.primary) VelvetColors.fg else VelvetColors.fg2
    val colorFilter = remember(tint) { ColorFilter.tint(tint) }
    Image(
        imageVector = if (action.primary) action.icon.activeVector else action.icon.restVector,
        contentDescription = null,
        modifier = Modifier.size(SheetDims.RowIcon),
        colorFilter = colorFilter,
    )
}

/**
 * The hairline over a row of a sheet, from where its words start ([start]) to as far from the other side as its words
 * stand from the sheet's edge.
 */
internal fun Modifier.sheetRule(start: Dp): Modifier = drawBehind {
    val end = size.width - SheetDims.RowSide.toPx()
    drawLine(SheetDims.RowRule, Offset(start.toPx(), 0f), Offset(end, 0f), 1.dp.toPx())
}
