package codes.afk.velvet.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.fog.glassOverVideo
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PhonePressable
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.TrackRowUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private val PanelWidth = 320.dp
private val PanelMaxHeight = 300.dp
private val CheckSize = 20.dp

/** A row of a panel: what it says, what it shows at its end, and whether it is the current choice. */
@Immutable private class PanelRow(val key: String, val label: String, val selected: Boolean, val value: String? = null)

private fun TrackRowUi.panelRow() = PanelRow(id?.let { "${it.groupIndex}-${it.trackIndex}" } ?: "off", label, selected)

/** The audio or subtitle picker: a fog-glass panel over the video with one row per track, the current one checked. */
@Composable
internal fun TrackPanel(
    @StringRes title: Int,
    tracks: ImmutableList<TrackRowUi>,
    formFactor: FormFactor,
    onSelect: (TrackRowUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(tracks) { tracks.map { it.panelRow() }.toImmutableList() }
    PanelList(stringResource(title), rows, formFactor, { index -> onSelect(tracks[index]) }, modifier)
}

/** A panel of actions with an optional value at the end of each ([value]), such as the stats overlay's On or Off. */
@Immutable internal class MenuItem(val key: String, val label: String, val value: String? = null)

@Composable
internal fun MenuPanel(
    items: ImmutableList<MenuItem>,
    formFactor: FormFactor,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows =
        remember(items) {
            items.map { PanelRow(it.key, it.label, selected = false, value = it.value) }.toImmutableList()
        }
    PanelList(stringResource(R.string.player_panel_options), rows, formFactor, { onChoose(items[it].key) }, modifier)
}

@Composable
private fun PanelList(
    title: String,
    rows: ImmutableList<PanelRow>,
    formFactor: FormFactor,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstFocus = remember { FocusRequester() }
    // On TV focus moves into the panel, onto the current choice.
    LaunchedEffect(formFactor) { if (formFactor == FormFactor.Tv) firstFocus.requestFocus() }
    val selected = rows.indexOfFirst { it.selected }.coerceAtLeast(0)
    // Starting the list at the current choice composes it, so that focus has something to land on.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selected)
    Column(
        modifier.width(PanelWidth).glassOverVideo().padding(vertical = VelvetSpacing.md).testTag("player:panel"),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xs),
    ) {
        BasicText(
            title.uppercase(),
            Modifier.padding(horizontal = VelvetSpacing.lg, vertical = VelvetSpacing.xs),
            style = VelvetTheme.typography.label,
        )
        LazyColumn(Modifier.heightIn(max = PanelMaxHeight).focusRestorer(), listState) {
            items(rows.size, key = { rows[it].key }, contentType = { "row" }) { index ->
                val row = rows[index]
                val focus = if (index == selected) Modifier.focusRequester(firstFocus) else Modifier
                if (formFactor == FormFactor.Tv) {
                    TvListRow({ onChoose(index) }, focus.fillMaxWidth().testTag("panel:${row.key}")) { RowContent(row) }
                } else {
                    PhonePressable({ onChoose(index) }, Modifier.fillMaxWidth().testTag("panel:${row.key}")) {
                        RowContent(row)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowContent(row: PanelRow) {
    val typography = VelvetTheme.typography
    Row(
        Modifier.fillMaxWidth().padding(horizontal = VelvetSpacing.lg, vertical = VelvetSpacing.md).semantics {
            selected = row.selected
            contentDescription = row.label
        },
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            row.label,
            Modifier.weight(1f),
            style = typography.titleMedium.copy(color = if (row.selected) VelvetColors.fg else VelvetColors.fg2),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        row.value?.let { BasicText(it, style = typography.dataSmall) }
        if (row.selected) {
            VelvetIcon(
                PhosphorIcon.Check,
                contentDescription = null,
                Modifier.size(CheckSize),
                active = true,
                tint = VelvetTheme.tint.tint,
            )
        } else {
            Box(Modifier.size(CheckSize))
        }
    }
}
