package codes.afk.velvet.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.RowGlyph
import codes.afk.velvet.core.designsystem.hanji.TvRowInks
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SoundUi
import codes.afk.velvet.feature.player.TrackRowUi
import codes.afk.velvet.feature.player.TuningActions
import java.util.Locale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private val PanelWidth = 320.dp
private val PanelMaxHeight = 300.dp
private val CheckSize = 20.dp
private val Hairline = 1.dp

/** The room a row's ring takes outside it, kept inside the list so the list never cuts it. */
private val RingRoom = VelvetSpacing.s1

/**
 * A panel over the film on TV: Hanji's surface, opaque (surface-2 under its hairline, the large radius), as the sheets
 * and side panels are. Nothing under it is read or blurred.
 */
internal fun Modifier.tvPanel(colors: VelvetColorScheme): Modifier =
    background(colors.surface2, VelvetShapes.lg).border(Hairline, colors.line, VelvetShapes.lg)

/** A row of a panel: what it says, what it shows at its end ([value]), and whether it is the current choice. */
@Immutable private class PanelRow(val key: String, val label: String, val selected: Boolean, val value: String? = null)

private fun TrackRowUi.panelRow() = PanelRow(id?.let { "${it.groupIndex}-${it.trackIndex}" } ?: "off", label, selected)

/** The audio or subtitle picker: a panel over the video with one row per track, the current one ticked. */
@Composable
internal fun TrackPanel(
    @StringRes title: Int,
    tracks: ImmutableList<TrackRowUi>,
    onSelect: (TrackRowUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(tracks) { tracks.map { it.panelRow() }.toImmutableList() }
    PanelList(stringResource(title), rows, { index -> onSelect(tracks[index]) }, modifier)
}

/**
 * The audio picker with night mode and dialogue boost under its tracks ([soundRows]): Down from the last track reaches
 * them, OK turns one on or off and focus stays on it.
 */
@Composable
internal fun AudioPanel(
    tracks: ImmutableList<TrackRowUi>,
    sound: SoundUi,
    onSelect: (TrackRowUi) -> Unit,
    tuning: TuningActions,
    modifier: Modifier = Modifier,
) {
    val rows = remember(tracks) { tracks.map { it.panelRow() }.toImmutableList() }
    PanelList(stringResource(R.string.player_audio), rows, { index -> onSelect(tracks[index]) }, modifier) {
        soundRows(sound, tuning)
    }
}

/**
 * The chapters' list: one row per chapter, its name (its place for one the file leaves unnamed) and where it starts,
 * the one playing ticked and focused when the panel opens. OK plays from the chapter focused ([onChoose], its index).
 */
@Composable
internal fun ChapterPanel(chapters: ChaptersUi, onChoose: (Int) -> Unit, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    val rows =
        remember(chapters, resources) {
            chapters.list
                .mapIndexed { index, chapter ->
                    PanelRow("chapter-$index", chapter.name(index, resources), index == chapters.current, chapter.time)
                }
                .toImmutableList()
        }
    PanelList(stringResource(R.string.player_chapters), rows, onChoose, modifier)
}

/** A panel's list: one row per choice, the current one focused when it opens, then whatever [footer] adds. */
@Composable
private fun PanelList(
    title: String,
    rows: ImmutableList<PanelRow>,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
    footer: LazyListScope.() -> Unit = {},
) {
    val firstFocus = remember { FocusRequester() }
    // Focus moves into the panel, onto the current choice.
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
    val selected = rows.indexOfFirst { it.selected }.coerceAtLeast(0)
    // Starting the list at the current choice composes it, so that focus has something to land on.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selected)
    val colors = VelvetTheme.colors
    Column(
        modifier
            .width(PanelWidth)
            .tvPanel(colors)
            .padding(vertical = VelvetSpacing.s3 - RingRoom)
            .testTag("player:panel")
    ) {
        PanelTitle(title, Modifier.padding(horizontal = VelvetSpacing.s4, vertical = VelvetSpacing.s2))
        LazyColumn(
            Modifier.heightIn(max = PanelMaxHeight).focusRestorer(),
            listState,
            contentPadding = PaddingValues(horizontal = VelvetSpacing.s2, vertical = RingRoom),
        ) {
            items(rows.size, key = { rows[it].key }, contentType = { "row" }) { index ->
                val row = rows[index]
                val focus = if (index == selected) Modifier.focusRequester(firstFocus) else Modifier
                TvListRow({ onChoose(index) }, focus.fillMaxWidth().testTag("panel:${row.key}")) { inks ->
                    RowContent(row, inks)
                }
            }
            footer()
        }
    }
}

/** A panel's name over its list ("SUBTITLES"): Hanji's small eyebrow, uppercase, in the quieter ink. */
@Composable
internal fun PanelTitle(title: String, modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.fgDim
    BasicText(title.uppercase(Locale.ROOT), modifier, style = VelvetTheme.type.smallEyebrow, color = { ink })
}

@Composable
private fun RowContent(row: PanelRow, inks: TvRowInks) {
    val type = VelvetTheme.type
    val colors = VelvetTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = VelvetSpacing.s3, vertical = VelvetSpacing.s3).semantics {
            selected = row.selected
            contentDescription = row.label
        },
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            row.label,
            Modifier.weight(1f),
            style = type.rowTitle,
            color = if (row.selected) inks.fg else inks.dim,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        row.value?.let { BasicText(it, style = type.mono, color = inks.dim, maxLines = 1) }
        if (row.selected) {
            RowGlyph(VelvetGlyph.Check, colors.accent, inks, Modifier.size(CheckSize))
        } else {
            Box(Modifier.size(CheckSize))
        }
    }
}
