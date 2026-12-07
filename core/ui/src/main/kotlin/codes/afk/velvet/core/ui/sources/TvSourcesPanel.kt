package codes.afk.velvet.core.ui.sources

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.hanji.SegmentsSize
import codes.afk.velvet.core.designsystem.hanji.TvFocusRow
import codes.afk.velvet.core.designsystem.hanji.TvRowFocus
import codes.afk.velvet.core.designsystem.hanji.TvSegmentedChoice
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvPanelEnd
import codes.afk.velvet.core.designsystem.tv.TvPanelStart
import codes.afk.velvet.core.ui.R
import kotlinx.collections.immutable.toImmutableList

// The TV mock's `.panel` (`tv-sources`): the subtitle 3 under the title; the filters 14 under it and 8 over the first
// release; a release 12 over and 13 under its words and 14 to either side, reaching 14 past the panel's words, its file
// name 6 and its status 8 under what is above them. 4 of the 8 over the first release are inside the list, so a focused
// row, which grows a little, is never cut there by the list's edge, which clips.
private val SubTop = 3.dp
private val FiltersTop = 14.dp
private val RingRoom = 4.dp
private val FiltersFoot = 8.dp - RingRoom
private val RowBleed = 14.dp
private val RowPadding = PaddingValues(start = RowBleed, end = RowBleed, top = 12.dp, bottom = 13.dp)
private val PanelGaps = SourceGaps(name = 6.dp, status = 8.dp)
private val ListFoot = 24.dp
private val WaitSize = 24.dp

/**
 * What a list of sources can be told on TV: a resolution ([onFilter]), a release by its row's key ([onChoose]), and to
 * ask the add-ons again ([onRetry]).
 */
public class TvSourcesActions(
    public val onFilter: (SourceFilter) -> Unit,
    public val onRetry: () -> Unit,
    public val onChoose: (String) -> Unit,
)

/**
 * The sources in the TV's panel (a `TvSidePanel`), the TV mock's `tv-sources`: "Sources", what they are for and how
 * many, the resolutions with their counts, and the releases, each a row of rich content that rises onto the lighter
 * surface in focus, its tags and size turning the exact accent, under a glow of the title's colour
 * (`ProvideTitleTint`). [entry] is the requester of where focus enters: the release in the card (Play's pick, or the
 * one playing), else the first. While the panel is [open] focus follows what it shows: from the spinner to the releases
 * as they arrive, or to Try again.
 */
@Composable
public fun TvSourcesPanel(
    sources: SourcesUi,
    open: Boolean,
    entry: FocusRequester,
    actions: TvSourcesActions,
    modifier: Modifier = Modifier,
) {
    FollowWhatArrives(sources.content, open, entry)
    Column(modifier) {
        Heading(sources)
        when (val content = sources.content) {
            SourcesContent.Searching ->
                // The panel keeps focus while there is nothing to choose yet.
                Box(
                    Modifier.focusRequester(entry)
                        .focusable()
                        .padding(start = TvPanelStart, top = FiltersTop)
                        .testTag("sources:searching")
                ) {
                    Spinner(size = WaitSize, color = VelvetTheme.colors.fgDim)
                }
            is SourcesContent.Found -> {
                if (content.filters.isNotEmpty()) TvFilters(content, actions.onFilter)
                FoundList(content, entry, actions.onChoose)
            }
            else -> TryAgain(actions.onRetry, entry)
        }
    }
}

/** "Sources", and what they are for and how many (`.ttl`, `.sub`). */
@Composable
private fun Heading(sources: SourcesUi) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val sides = Modifier.padding(start = TvPanelStart, end = TvPanelEnd)
    BasicText(stringResource(R.string.sources_title), sides, style = type.title, color = { colors.fg }, maxLines = 1)
    BasicText(
        sourcesLine(sources),
        sides.padding(top = SubTop),
        style = type.caption,
        color = { colors.fgDim },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** No add-on has it, or none answered: that, as a row that asks again. */
@Composable
private fun TryAgain(onRetry: () -> Unit, entry: FocusRequester) {
    TvFocusRow(
        onRetry,
        Modifier.padding(start = TvPanelStart - RowBleed, end = TvPanelEnd - RowBleed, top = FiltersTop)
            .focusRequester(entry)
            .testTag("btn:retry"),
    ) { inks ->
        BasicText(
            "${stringResource(R.string.sources_nobody_has_it)} · ${stringResource(R.string.sources_try_again)}",
            Modifier.padding(RowPadding),
            style = VelvetTheme.type.sub,
            color = inks.fg,
        )
    }
}

/** The kind of content focus was last in. Plain: an effect writes it. */
private class Kind(var of: Any)

/** Focus goes to [entry] as what the [open] panel shows becomes something else; `TvSidePanel` put it there first. */
@Composable
private fun FollowWhatArrives(content: SourcesContent, open: Boolean, entry: FocusRequester) {
    val kind = content::class
    val last = remember { Kind(kind) }
    LaunchedEffect(kind, open) {
        if (open && last.of != kind) {
            withFrameNanos {}
            entry.requestFocus()
        }
        last.of = kind
    }
}

@Composable
private fun ColumnScope.FoundList(found: SourcesContent.Found, entry: FocusRequester, onChoose: (String) -> Unit) {
    val enters = found.rows.firstOrNull()?.key
    val line = VelvetTheme.colors.line
    LazyColumn(
        Modifier.weight(1f).focusRestorer().testTag("sources:list"),
        contentPadding =
            PaddingValues(
                start = TvPanelStart - RowBleed,
                end = TvPanelEnd - RowBleed,
                top = RingRoom,
                bottom = ListFoot,
            ),
    ) {
        items(found.rows, key = { it.key }, contentType = { "source" }) { row ->
            TvFocusRow(
                { onChoose(row.key) },
                Modifier.fillMaxWidth()
                    .then(if (row.key == enters) Modifier.focusRequester(entry) else Modifier)
                    .testTag("source:${row.key}"),
                focus = TvRowFocus.Raise,
            ) { inks ->
                SourceWords(
                    row,
                    rememberRowInks(inks),
                    PanelGaps,
                    Modifier.fillMaxWidth()
                        .semantics { if (row.isPlaying) selected = true }
                        .hairlineUnder(line)
                        .padding(RowPadding),
                )
            }
        }
    }
}

/** Brings a focused item into view with [room] beyond it on either side, as far as the scroll goes. */
@OptIn(ExperimentalFoundationApi::class)
private class KeepRoom(private val room: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val before = offset - room
        val after = offset + size + room - containerSize
        return when {
            before < 0f -> before
            after > 0f -> after
            else -> 0f
        }
    }
}

// A title offered in every resolution has more filters than the panel is wide: they scroll, and focus brings each into
// view with the panel's side beyond it (inside the scroll), so a grown segment is never cut at the panel's edge.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TvFilters(found: SourcesContent.Found, onFilter: (SourceFilter) -> Unit) {
    val room = with(LocalDensity.current) { TvPanelEnd.toPx() }
    val keepRoom = remember(room) { KeepRoom(room) }
    val filters = found.filters
    val labels = remember(filters) { filters.map { it.segmentLabel }.toImmutableList() }
    val chosen = filters.indexOfFirst { it.selected }.coerceAtLeast(0)
    CompositionLocalProvider(LocalBringIntoViewSpec provides keepRoom) {
        Row(
            Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = TvPanelStart, end = TvPanelEnd, top = FiltersTop, bottom = FiltersFoot)
                .testTag("sources:filters")
        ) {
            TvSegmentedChoice(labels, chosen, { onFilter(filters[it].filter) }, size = SegmentsSize.Small)
        }
    }
}

/** A filter as the TV's segment says it, as its mock does: its resolution and how many there are ("4K 3"). */
private val SourceFilterUi.segmentLabel: String
    get() = "$label $count"
