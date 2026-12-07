package codes.afk.velvet.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import codes.afk.velvet.core.designsystem.component.SwitchSize
import codes.afk.velvet.core.designsystem.component.VelvetSwitch
import codes.afk.velvet.core.designsystem.hanji.RowGlyph
import codes.afk.velvet.core.designsystem.hanji.StatusPill
import codes.afk.velvet.core.designsystem.hanji.TvRowInks
import codes.afk.velvet.core.designsystem.hanji.rememberStillRowInks
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.GroupValue
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvListRow

// The TV mock's `.ta-row`: 11 dp above and below; 14 dp inside the focus's fill at each side (the sources' rows).
private val RowVertical = 11.dp
internal val TvRowInset = 14.dp
private val RowGap = 12.dp
private val Glyph = 20.dp
private val Hairline = 1.dp

// A choice's dialog: Hanji's surface (`.hj-surface`): the second surface under a hairline at the medium radius.
private val DialogWidthTv = 440.dp
private val DialogWidthPhone = 340.dp
private val DialogVertical = 20.dp
private val DialogSide = 20.dp
private val DialogTitleGap = 8.dp
private val OptionsHeight = 360.dp
private val OptionVertical = 10.dp

/**
 * On TV the options stand 8 dp in from the dialog's sides, so a focused one's fill and ring never meet its edge; the
 * list leaves its ring 4 dp of room, and the words stay lined up with the title.
 */
private val TvOptionsInset = 8.dp
private val RingRoom = 4.dp
private val Tick = 18.dp
private val MarkTop = 6.dp

/**
 * What is inside a TV settings row (the mock's `.ta-row`): the title and the line under it, then the value (as a status
 * pill where it says one) and the chevron, or the switch, or the plus of "Add an add-on", in the row's [inks] (which
 * turn to the label's ink on the focus's accent). It stands 14 dp inside the row's focus fill, so the words line up
 * with the pane's eyebrow when the row is 14 dp wider than the pane.
 */
@Composable
internal fun RowContent(row: SettingsRow, inks: TvRowInks, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    Row(
        modifier.fillMaxWidth().padding(horizontal = TvRowInset, vertical = RowVertical),
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (row) {
            is SettingsRow.Value -> {
                RowWords(row.title, row.detail, inks, Modifier.weight(1f))
                if (row.status != null) StatusPill(row.value, row.status, icon = row.status.glyph)
                else GroupValue(row.value, swatch = row.swatch, chevron = row.chevron, inks = inks)
            }
            is SettingsRow.Toggle -> {
                RowWords(row.title, row.detail, inks, Modifier.weight(1f))
                VelvetSwitch(row.on, size = SwitchSize.Large, inks = inks)
            }
            is SettingsRow.Add -> {
                RowGlyph(VelvetGlyph.Plus, colors.fg, inks, Modifier.size(Glyph))
                RowWords(row.title, null, inks, Modifier.weight(1f))
            }
        }
    }
}

/** A row's title in the ink and the line under it in the dim ink, each as the row's [inks] turn them. */
@Composable
private fun RowWords(title: String, detail: String?, inks: TvRowInks, modifier: Modifier = Modifier) {
    val type = VelvetTheme.type
    Column(modifier) {
        BasicText(title, style = type.rowTitle, color = inks.fg)
        if (detail != null) BasicText(detail, style = type.sub, color = inks.dim)
    }
}

/** A hairline across the top of a TV row, between its fill's insets: under the fill, which covers it in focus. */
internal fun Modifier.rowLine(colors: VelvetColorScheme): Modifier = drawWithCache {
    val inset = TvRowInset.toPx()
    val height = Hairline.toPx()
    onDrawBehind { drawRect(colors.line, Offset(inset, 0f), Size(size.width - inset * 2, height)) }
}

/** A group's label over a TV pane (`.ap-eyebrow`): uppercased, in the dim ink. [text] is as the resources have it. */
@Composable
internal fun PaneEyebrow(text: String, modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.fgDim
    BasicText(
        remember(text) { text.uppercase() },
        modifier,
        style = VelvetTheme.type.groupLabel,
        color = { ink },
        maxLines = 1,
    )
}

/**
 * A choice in a dialog, TV's and the phone's where there is no sheet: Hanji's surface with the [content]'s title and
 * its options, the current one ticked in the accent. On the phone an option is tapped; on TV it is a list row and focus
 * starts on the current one. Back or a tap outside closes it.
 */
@Composable
internal fun ChoiceDialog(content: ChoiceContent, tv: Boolean, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        val colors = VelvetTheme.colors
        Column(
            Modifier.width(if (tv) DialogWidthTv else DialogWidthPhone)
                .surfaceCard(colors)
                .padding(vertical = DialogVertical)
                .testTag("settings:dialog"),
            verticalArrangement = Arrangement.spacedBy(DialogTitleGap),
        ) {
            BasicText(
                content.title,
                Modifier.padding(horizontal = DialogSide),
                style = VelvetTheme.type.title,
                color = { colors.fg },
            )
            val start = remember(content) { FocusRequester() }
            val first = content.options.indexOfFirst { it.selected }.coerceAtLeast(0)
            if (tv) {
                LaunchedEffect(content) {
                    // The list is laid out a frame after the dialog opens: one frame later there is a row to focus.
                    withFrameNanos {}
                    start.requestFocus()
                }
            }
            val inset = if (tv) TvOptionsInset else 0.dp
            LazyColumn(
                Modifier.heightIn(max = OptionsHeight).padding(horizontal = if (tv) inset - RingRoom else 0.dp),
                contentPadding = if (tv) PaddingValues(RingRoom) else PaddingValues(),
            ) {
                itemsIndexed(content.options, key = { index, _ -> index }, contentType = { _, _ -> "option" }) {
                    index,
                    option ->
                    val target = if (index == first) Modifier.focusRequester(start) else Modifier
                    OptionRow(option, tv, DialogSide - inset, target)
                }
            }
        }
    }
}

@Composable
private fun OptionRow(option: Option, tv: Boolean, side: Dp, modifier: Modifier = Modifier) {
    val line: @Composable (TvRowInks) -> Unit = { inks ->
        val colors = VelvetTheme.colors
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = side, vertical = OptionVertical),
            horizontalArrangement = Arrangement.spacedBy(RowGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                RowWords(option.label, option.detail, inks)
                option.mark?.let { Box(Modifier.padding(top = MarkTop)) { it() } }
            }
            if (option.selected) RowGlyph(VelvetGlyph.Check, colors.accent, inks, Modifier.size(Tick), active = true)
        }
    }
    val tag = Modifier.testTag("option:${option.label}")
    if (tv) {
        // A line only to be read (a licence) takes focus too: focus is what scrolls the list to it.
        TvListRow(onClick = option.onPick ?: {}, modifier = modifier.fillMaxWidth().then(tag)) { inks -> line(inks) }
    } else if (option.onPick == null) {
        Box(modifier.then(tag)) { line(rememberStillRowInks()) }
    } else {
        Box(modifier.then(tag).rowPress(option.onPick, contentInset = DialogSide)) { line(rememberStillRowInks()) }
    }
}

/**
 * A line that says something went wrong, at the foot of a page (Hanji's surface): it goes by itself after a few
 * seconds.
 */
@Composable
internal fun ProblemNote(text: String, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    BasicText(
        text,
        modifier.surfaceCard(colors).padding(horizontal = DialogSide, vertical = DialogTitleGap * 2),
        style = VelvetTheme.type.body,
        color = { colors.fg },
    )
}

/** Lays this out [by] wider than its room each side (CSS's negative side margins). */
internal fun Modifier.outset(by: Dp): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val placeable =
        measurable.measure(
            constraints.copy(
                minWidth = constraints.minWidth + extra * 2,
                maxWidth = constraints.maxWidth + extra * 2,
            )
        )
    layout(placeable.width - extra * 2, placeable.height) { placeable.place(-extra, 0) }
}

/** Hanji's surface (`.hj-surface`): the second surface under a hairline, at the medium radius. */
internal fun Modifier.surfaceCard(colors: VelvetColorScheme): Modifier = drawWithCache {
    val corner = VelvetRadius.md.toPx()
    val half = Hairline.toPx() / 2f
    val stroke = Stroke(Hairline.toPx())
    onDrawBehind {
        drawRoundRect(colors.surface2, cornerRadius = CornerRadius(corner))
        drawRoundRect(
            colors.line,
            topLeft = Offset(half, half),
            size = Size(size.width - 2 * half, size.height - 2 * half),
            cornerRadius = CornerRadius(corner - half),
            style = stroke,
        )
    }
}
