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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.phone.rowPress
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

/** The actions straight on the sheet, a hairline between rows from where the words start (Hanji's List rows). */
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
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val detail = action.detail
    Row(
        Modifier.fillMaxWidth()
            // With a line under its verb the row is as tall as a choice with its meaning, and grows with its words.
            .then(
                if (detail == null) Modifier.height(SheetDims.RowHeight) else Modifier.heightIn(SheetDims.PickMinHeight)
            )
            .then(if (ruled) Modifier.sheetRule(SheetDims.RowRuleStart, colors.line) else Modifier)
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
                style = type.body,
                color = { colors.fg },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Column(Modifier.weight(1f)) {
                BasicText(action.label, style = type.body, color = { colors.fg })
                BasicText(
                    detail,
                    Modifier.padding(top = SheetDims.PickMeaningGap),
                    style = type.sub,
                    color = { colors.fgDim },
                )
            }
        }
        action.value?.let { BasicText(it, style = type.sub, color = { colors.fgDim }, maxLines = 1) }
    }
}

/**
 * An action's glyph. The outline at rest, as every row: even a glyph that is a fact elsewhere (Mark watched's check is
 * solid on a watched episode but an outline here); the primary row (Play, a solid transport glyph) keeps its solid, in
 * the ink, the others dim.
 */
@Composable
private fun RowGlyph(action: SheetAction) {
    val colors = VelvetTheme.colors
    val tint = if (action.primary) colors.fg else colors.fgDim
    val colorFilter = remember(tint) { ColorFilter.tint(tint) }
    Image(
        imageVector = if (action.primary) action.icon.activeVector else action.icon.restVector,
        contentDescription = null,
        modifier = Modifier.size(SheetDims.RowIcon),
        colorFilter = colorFilter,
    )
}

/**
 * The hairline in [color] over a row of a sheet, from where its words start ([start]) to as far from the other side as
 * its words stand from the sheet's edge.
 */
internal fun Modifier.sheetRule(start: Dp, color: Color): Modifier = drawBehind {
    val end = size.width - SheetDims.RowSide.toPx()
    drawLine(color, Offset(start.toPx(), 0f), Offset(end, 0f), 1.dp.toPx())
}
