package codes.afk.velvet.feature.detail.ui.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvLiftSurface
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.SourceFilterUi
import codes.afk.velvet.feature.detail.SourceRowUi
import codes.afk.velvet.feature.detail.SourcesContent
import codes.afk.velvet.feature.detail.SourcesUi
import codes.afk.velvet.feature.detail.ui.MenuItem
import codes.afk.velvet.feature.detail.ui.SourceBadges
import codes.afk.velvet.feature.detail.ui.SourceSize
import codes.afk.velvet.feature.detail.ui.SourceStatusLine
import codes.afk.velvet.feature.detail.ui.sourcesLine
import kotlinx.collections.immutable.ImmutableList

// The TV mock's `.panel`: its words 32 in; the releases 16 in, 4 apart, each 12 by 16 inside.
private val PanelSide = 32.dp
private val LineTop = 4.dp
private val FiltersPadding = PaddingValues(start = PanelSide, end = PanelSide, top = 16.dp, bottom = 10.dp)
private val ListSide = 16.dp
private val RowGap = 4.dp
private val RowPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
private val FileTop = 7.dp
private val StatusTop = 6.dp
private val ListFoot = 24.dp
private val SegmentHeight = 28.dp
private val SegmentSide = 13.dp
private val CountGap = 5.dp
private val MenuGap = 14.dp
private val MenuIcon = 21.dp
private val WaitSize = 24.dp

/**
 * The sources in the TV's panel: "Sources", what they are for and how many, the resolutions, and the releases, the one
 * Play picks first. [pick] is its requester, where focus enters the panel. A release starts it ([onChoose]).
 */
@Composable
internal fun ColumnScope.TvSourcesPanel(
    sources: SourcesUi,
    actions: DetailActions,
    pick: FocusRequester,
    onChoose: (String) -> Unit,
) {
    val type = VelvetTheme.typography
    BasicText(
        stringResource(R.string.detail_sources),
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
    when (val content = sources.content) {
        SourcesContent.Searching -> Spinner(Modifier.padding(PanelSide), size = WaitSize, color = VelvetColors.fg2)
        is SourcesContent.Found -> {
            if (content.filters.isNotEmpty()) TvFilters(content, actions)
            LazyColumn(
                Modifier.weight(1f).focusRestorer().testTag("sources:list"),
                contentPadding = PaddingValues(start = ListSide, end = ListSide, bottom = ListFoot),
                verticalArrangement = Arrangement.spacedBy(RowGap),
            ) {
                items(content.rows, key = { it.key }) { row ->
                    TvSourceRow(row, { onChoose(row.key) }, if (row.isPick) Modifier.focusRequester(pick) else Modifier)
                }
            }
        }
        else ->
            TvListRow(actions::onRetry, Modifier.padding(ListSide).testTag("btn:retry")) {
                BasicText(
                    "${stringResource(R.string.detail_nobody_has_it)} · ${stringResource(R.string.detail_try_again)}",
                    Modifier.padding(RowPadding),
                    style = type.resumeLine,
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
private fun TvFilters(found: SourcesContent.Found, actions: DetailActions) {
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
                TvFilter(filter, { actions.onSourceFilter(filter.filter) }, Modifier.testTag("segment:$index"))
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

/** `.src` on TV: badges and size, the file on one line, and whether it is ready. */
@Composable
private fun TvSourceRow(row: SourceRowUi, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TvListRow(onClick, modifier.fillMaxWidth().testTag("source:${row.key}")) {
        Column(Modifier.padding(RowPadding)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceBadges(row.badges, Modifier.weight(1f))
                row.size?.let { SourceSize(it) }
            }
            row.name?.let {
                BasicText(
                    it,
                    Modifier.padding(top = FileTop),
                    style = VelvetTheme.typography.releaseName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SourceStatusLine(row, Modifier.padding(top = StatusTop))
        }
    }
}

/** What "⋯" offers, on TV: a row per action, each a glyph and its words. */
@Composable
internal fun ColumnScope.TvMenuPanel(title: String, items: ImmutableList<MenuItem>, onPick: (MenuItem) -> Unit) {
    BasicText(
        title,
        Modifier.padding(horizontal = PanelSide),
        style = VelvetTheme.typography.sectionTitle,
        maxLines = 1,
    )
    Column(
        Modifier.padding(start = ListSide, end = ListSide, top = MenuGap),
        verticalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        items.forEach { item ->
            TvListRow({ onPick(item) }, Modifier.fillMaxWidth().testTag("menu:${item.label}")) {
                Row(
                    Modifier.padding(RowPadding),
                    horizontalArrangement = Arrangement.spacedBy(MenuGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VelvetIcon(item.icon, null, Modifier.size(MenuIcon), tint = VelvetColors.fg2)
                    BasicText(item.label, style = VelvetTheme.typography.sheetAction)
                }
            }
        }
    }
    Box(Modifier.height(ListFoot))
}
