package codes.afk.velvet.core.ui.sources

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvLiftSurface
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.core.ui.R

// The TV mock's `.panel`: its words 32 in; the releases 16 in, 4 apart, each 12 by 16 inside.
private val PanelSide = 32.dp
private val LineTop = 4.dp
private val FiltersPadding = PaddingValues(start = PanelSide, end = PanelSide, top = 16.dp, bottom = 10.dp)
private val ListSide = 16.dp
private val RowGap = 4.dp
private val RowPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
private val EyebrowGap = 7.dp
private val FileTop = 7.dp
private val StatusTop = 6.dp
private val ListFoot = 24.dp
private val SegmentHeight = 28.dp
private val SegmentSide = 13.dp
private val CountGap = 5.dp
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
 * The sources in the TV's panel (a `TvSidePanel`): "Sources", what they are for and how many, the resolutions, and the
 * releases. [entry] is the requester of where focus enters: the release in the card (Play's pick, or the one playing),
 * else the first. While the panel is [open] focus follows what it shows: from the spinner to the releases as they
 * arrive, or to Try again.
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
                Box(Modifier.focusRequester(entry).focusable().padding(PanelSide).testTag("sources:searching")) {
                    Spinner(size = WaitSize, color = VelvetColors.fg2)
                }
            is SourcesContent.Found -> {
                if (content.filters.isNotEmpty()) TvFilters(content, actions.onFilter)
                FoundList(content, entry, actions.onChoose)
            }
            else ->
                TvListRow(actions.onRetry, Modifier.focusRequester(entry).padding(ListSide).testTag("btn:retry")) {
                    BasicText(
                        "${stringResource(R.string.sources_nobody_has_it)} · " +
                            stringResource(R.string.sources_try_again),
                        Modifier.padding(RowPadding),
                        style = VelvetTheme.typography.resumeLine,
                    )
                }
        }
    }
}

/** "Sources", and what they are for and how many. */
@Composable
private fun ColumnScope.Heading(sources: SourcesUi) {
    val type = VelvetTheme.typography
    BasicText(
        stringResource(R.string.sources_title),
        Modifier.padding(horizontal = PanelSide),
        style = type.sectionTitle,
    )
    BasicText(
        sourcesLine(sources),
        Modifier.padding(start = PanelSide, end = PanelSide, top = LineTop),
        style = type.sheetSubtitle,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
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
    LazyColumn(
        Modifier.weight(1f).focusRestorer().testTag("sources:list"),
        contentPadding = PaddingValues(start = ListSide, end = ListSide, bottom = ListFoot),
        verticalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        items(found.rows, key = { it.key }, contentType = { "source" }) { row ->
            TvSourceRow(
                row,
                { onChoose(row.key) },
                if (row.key == enters) Modifier.focusRequester(entry) else Modifier,
            )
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
// view with the panel's side beyond it (inside the scroll), so a pill's light is never cut at the panel's edge.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TvFilters(found: SourcesContent.Found, onFilter: (SourceFilter) -> Unit) {
    val room = with(LocalDensity.current) { PanelSide.toPx() }
    val keepRoom = remember(room) { KeepRoom(room) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides keepRoom) {
        Row(
            Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(FiltersPadding)
                .testTag("sources:filters")
        ) {
            found.filters.forEachIndexed { index, filter ->
                TvFilter(filter, { onFilter(filter.filter) }, Modifier.testTag("segment:$index"))
            }
        }
    }
}

@Composable
private fun TvFilter(filter: SourceFilterUi, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TvLiftSurface(onClick = onClick, shape = VelvetShapes.pill, modifier = modifier) {
        val type = VelvetTheme.typography.segment
        Row(
            Modifier.then(
                    if (filter.selected) Modifier.background(VelvetColors.chromeOn, VelvetShapes.pill) else Modifier
                )
                .height(SegmentHeight)
                .padding(horizontal = SegmentSide),
            horizontalArrangement = Arrangement.spacedBy(CountGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                filter.label,
                style =
                    if (filter.selected) type.copy(color = VelvetColors.chrome, fontWeight = FontWeight.SemiBold)
                    else type,
            )
            BasicText(filter.count.toString(), style = type.copy(color = VelvetColors.fg3))
        }
    }
}

/** `.src` on TV: badges and size, the file on one line, and whether it is ready; "Playing now" over the one playing. */
@Composable
private fun TvSourceRow(row: SourceRowUi, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TvListRow(onClick, modifier.fillMaxWidth().testTag("source:${row.key}")) {
        Column(Modifier.padding(RowPadding).semantics { if (row.isPlaying) selected = true }) {
            row.card
                ?.takeIf { it == SourceCard.PlayingNow }
                ?.let { SourceEyebrow(it, Modifier.padding(bottom = EyebrowGap)) }
            SourceFacts(row)
            SourceName(row, maxLines = 1, Modifier.padding(top = FileTop))
            SourceStatusLine(row, Modifier.padding(top = StatusTop))
        }
    }
}
