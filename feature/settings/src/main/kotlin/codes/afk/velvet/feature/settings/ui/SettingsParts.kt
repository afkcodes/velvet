package codes.afk.velvet.feature.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import codes.afk.velvet.core.designsystem.component.VelvetSwitch
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvListRow

private val TileSize = 34.dp
private val TileShape = RoundedCornerShape(9.dp)
private val TileFill = Color(0xFF2A2A2E)
private val DotSize = 7.dp

/**
 * What is inside a row, the same on both form factors: the tile, the title and detail, then the value and chevron, or
 * the switch, which [press] tells when its row is pressed.
 */
@Composable
internal fun RowContent(row: SettingsRow, modifier: Modifier = Modifier, press: PressSource? = null) {
    val typography = VelvetTheme.typography
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (row) {
            is SettingsRow.Value -> {
                row.tile?.let { Tile(it, row.lightTile) }
                Column(Modifier.weight(1f)) {
                    BasicText(row.title, style = typography.cardTitle.copy(fontSize = 15.sp))
                    row.detail?.let { BasicText(it, style = typography.meta) }
                }
                ValueEnd(row)
            }
            is SettingsRow.Toggle -> {
                Column(Modifier.weight(1f)) {
                    BasicText(row.title, style = typography.cardTitle.copy(fontSize = 15.sp))
                    row.detail?.let { BasicText(it, style = typography.meta) }
                }
                VelvetSwitch(row.on, press = press)
            }
            is SettingsRow.Add -> {
                VelvetIcon(VelvetGlyph.Plus, null, Modifier.size(20.dp))
                BasicText(row.title, style = typography.cardTitle.copy(fontSize = 15.sp))
            }
        }
    }
}

@Composable
private fun Tile(letters: String, light: Boolean) {
    Box(
        Modifier.size(TileSize).background(if (light) VelvetColors.action else TileFill, TileShape),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            letters,
            style =
                VelvetTheme.typography.cardTitle.copy(
                    color = if (light) VelvetColors.onAction else VelvetColors.fg,
                    fontSize = 14.sp,
                ),
        )
    }
}

@Composable
private fun ValueEnd(row: SettingsRow.Value) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        row.dot?.let { dot ->
            Spacer(
                Modifier.size(DotSize)
                    .background(if (dot == Dot.Ok) VelvetColors.ok else VelvetColors.warn, VelvetShapes.circle)
            )
        }
        if (row.value.isNotEmpty()) BasicText(row.value, style = VelvetTheme.typography.facts.copy(fontSize = 14.sp))
        if (row.chevron) VelvetIcon(VelvetGlyph.ChevronRight, null, Modifier.size(16.dp), tint = VelvetColors.fg2)
    }
}

/**
 * A choice in a dialog, TV's and the phone's where there is no sheet: a card with the [content]'s title and its
 * options, the current one ticked. On the phone an option is tapped; on TV it is a list row and focus starts on the
 * current one. Back or a tap outside closes it.
 */
@Composable
internal fun ChoiceDialog(content: ChoiceContent, tv: Boolean, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.width(if (tv) 420.dp else 340.dp)
                .background(VelvetColors.card, VelvetShapes.group)
                .padding(vertical = VelvetSpacing.lg)
                .testTag("settings:dialog"),
            verticalArrangement = Arrangement.spacedBy(VelvetSpacing.sm),
        ) {
            BasicText(content.title, Modifier.padding(horizontal = 20.dp), style = VelvetTheme.typography.sectionTitle)
            val start = remember(content) { FocusRequester() }
            val first = content.options.indexOfFirst { it.selected }.coerceAtLeast(0)
            if (tv) {
                LaunchedEffect(content) {
                    // The list is laid out a frame after the dialog opens: one frame later there is a row to focus.
                    withFrameNanos {}
                    start.requestFocus()
                }
            }
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                itemsIndexed(content.options) { index, option ->
                    val target = if (index == first) Modifier.focusRequester(start) else Modifier
                    OptionRow(option, tv, target)
                }
            }
        }
    }
}

@Composable
private fun OptionRow(option: Option, tv: Boolean, modifier: Modifier = Modifier) {
    val line: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                BasicText(option.label, style = VelvetTheme.typography.cardTitle.copy(fontSize = 15.sp))
                option.detail?.let { BasicText(it, style = VelvetTheme.typography.meta) }
                option.mark?.let { Box(Modifier.padding(top = 6.dp)) { it() } }
            }
            if (option.selected) VelvetIcon(VelvetGlyph.Check, null, Modifier.size(18.dp), active = true)
        }
    }
    val tag = Modifier.testTag("option:${option.label}")
    if (tv) {
        // A line only to be read (a licence) takes focus too: focus is what scrolls the list to it.
        TvListRow(onClick = option.onPick ?: {}, modifier = modifier.fillMaxWidth().then(tag)) { line() }
    } else if (option.onPick == null) {
        Box(modifier.then(tag)) { line() }
    } else {
        Box(modifier.then(tag).rowPress(option.onPick, contentInset = 20.dp)) { line() }
    }
}
