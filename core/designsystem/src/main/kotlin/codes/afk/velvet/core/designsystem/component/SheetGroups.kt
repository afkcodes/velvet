package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

/**
 * One rounded group of a sheet (`.acts3`), 12 dp in from its sides: a sheet's actions stand in one, a setting's choices
 * in another, and rows of a body's own (the player's sound switches) may stand in one too.
 */
@Composable
public fun SheetGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(SheetDims.GroupRadius)
    Column(
        modifier
            .padding(horizontal = SheetDims.GroupSide)
            .clip(shape)
            .background(SheetDims.GroupFill)
            .border(1.dp, SheetDims.GroupRim, shape),
        content = content,
    )
}

/**
 * A sheet's actions in one rounded group, for a [SheetContent.body] that shows them under something of its own (what a
 * release is) or that scrolls (the player's More, taller than the sheet in landscape). A row runs its action and leaves
 * the sheet up: what the action does with the sheet (lower it, show something else in its place) is its own to say.
 */
@Composable
public fun SheetActionGroup(actions: ImmutableList<SheetAction>, modifier: Modifier = Modifier) {
    SheetActionRows(actions, onAction = { it.onClick() }, modifier)
}

/** The actions in one rounded group, a hairline between rows from where the words start. */
@Composable
internal fun SheetActionRows(
    actions: ImmutableList<SheetAction>,
    onAction: (SheetAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    SheetGroup(modifier) {
        actions.forEachIndexed { index, action -> SheetRow(action, ruled = index > 0, onClick = { onAction(action) }) }
    }
}

@Composable
private fun SheetRow(action: SheetAction, ruled: Boolean, onClick: () -> Unit) {
    val type = VelvetTheme.typography
    Row(
        Modifier.fillMaxWidth()
            .height(SheetDims.RowHeight)
            .then(if (ruled) Modifier.rule() else Modifier)
            .rowPress(onClick, contentDescription = action.label)
            .padding(horizontal = SheetDims.RowPadding)
            .testTag("sheet:action:${action.label}"),
        horizontalArrangement = Arrangement.spacedBy(SheetDims.RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowGlyph(action)
        BasicText(
            action.label,
            Modifier.weight(1f),
            style = type.sheetAction,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        action.value?.let { BasicText(it, style = type.sheetValue, maxLines = 1) }
    }
}

/**
 * An action's glyph. Remix's line at rest, as the mock draws every row, even for an icon that is a fact elsewhere (Mark
 * watched's check is solid on a watched episode but a line here); the primary row (Play, a solid transport glyph) keeps
 * its fill.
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

/** The hairline over a row, from where its words start. */
private fun Modifier.rule(): Modifier = drawBehind {
    drawLine(SheetDims.RowRule, Offset(SheetDims.RowRuleStart.toPx(), 0f), Offset(size.width, 0f), 1.dp.toPx())
}
