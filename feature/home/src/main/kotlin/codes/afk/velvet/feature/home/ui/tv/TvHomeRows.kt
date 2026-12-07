package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.data.artKey
import codes.afk.velvet.core.data.lacksArt
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.hanji.SectionHeader
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.tv.TvCardRow
import codes.afk.velvet.core.designsystem.tv.tvWidth
import codes.afk.velvet.core.ui.TvContinueCard
import codes.afk.velvet.core.ui.TvPosterCard
import codes.afk.velvet.core.ui.TvRows
import codes.afk.velvet.core.ui.TvRowsState
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.RowItem
import codes.afk.velvet.feature.home.RowUi
import codes.afk.velvet.feature.home.ui.SkeletonRow

/**
 * Where the row focus is in stands (`.th-rows`, 310 dp down a 540 dp screen): under the hero's buttons while focus is
 * on them, and where the first row stood once focus is in the rows, the rows above it gone.
 */
internal val RowsTop = 310.dp

/** Room under each row: the next one starts below the screen's foot while this one stands at [RowsTop]. */
private val RowGap = 32.dp

/** The stack of rows under the hero: continue watching, then the catalogs. */
@Composable
internal fun TvHomeRows(
    content: HomeContent.Loaded,
    state: TvRowsState,
    actions: HomeActions,
    targets: RowFocusTargets,
    restoreKey: String?,
    modifier: Modifier = Modifier,
) {
    val items = content.items
    TvRows(
        rowCount = items.size,
        rowKey = { items[it].key },
        state = state,
        top = RowsTop,
        navRequester = targets.play,
        contentRequester = targets.content,
        modifier = modifier.testTag("home:rows"),
    ) { index ->
        val first = if (index == 0) targets.firstRow else null
        val row = Modifier.padding(bottom = RowGap)
        when (val item = items[index]) {
            is RowItem.Continue -> ContinueRow(item, actions, first, targets.restore, restoreKey, row)
            is RowItem.Catalog ->
                if (item.row.isWaiting) WaitingRow(item.row, row)
                else CatalogRow(item.row, actions, first, targets.restore, restoreKey, row)
        }
    }
}

@Composable
private fun ContinueRow(
    item: RowItem.Continue,
    actions: HomeActions,
    first: FocusRequester?,
    restore: FocusRequester,
    restoreKey: String?,
    modifier: Modifier = Modifier,
) {
    val cards = item.cards
    TvCardRow(
        count = cards.size,
        key = { cards[it].videoId },
        modifier = modifier.testTag("row:continue"),
        kind = CardKind.Wide,
        focusRequester = first,
        heading = { Heading(stringResource(R.string.home_continue_watching), count = cards.size.toString()) },
    ) { index ->
        val card = cards[index]
        TvContinueCard(
            model = card,
            onClick = { actions.onResume(card.type, card.videoId) },
            onLongClick = { actions.onOpenTitle(card.type, card.titleId) },
            modifier =
                Modifier.testTag("card:continue/${card.videoId}")
                    .onFocusChanged { if (it.hasFocus) actions.onContinueFocused(card) }
                    .restoreTarget("continue/${card.videoId}", restoreKey, restore),
        )
    }
}

@Composable
private fun CatalogRow(
    row: RowUi,
    actions: HomeActions,
    first: FocusRequester?,
    restore: FocusRequester,
    restoreKey: String?,
    modifier: Modifier = Modifier,
) {
    val titles = row.titles
    TvCardRow(
        count = titles.size,
        key = { titles[it].id },
        modifier = modifier.testTag("row:${row.key}"),
        focusRequester = first,
        heading = { Heading(row.heading) },
    ) { index ->
        val title = titles[index]
        // The last title coming into view is the signal to fetch the page after it.
        if (index == titles.lastIndex && row.canLoadMore) {
            LaunchedEffect(row.key, titles.size) { actions.onLoadMore(row.key) }
        }
        // A tile in view without its own backdrop or logo asks for them while it is here.
        if (title.lacksArt) {
            DisposableEffect(title.artKey) {
                actions.onArtShown(title)
                onDispose { actions.onArtHidden(title) }
            }
        }
        TvPosterCard(
            title = title,
            onClick = { actions.onOpenTitle(title.type, title.id) },
            modifier =
                Modifier.testTag("card:${row.key}/${title.id}")
                    .onFocusChanged { if (it.hasFocus) actions.onTitleFocused(row, title) }
                    .restoreTarget("${row.key}/${title.id}", restoreKey, restore),
            onLongClick = { actions.onPlayTitle(title.type, title.id) },
        )
    }
}

/** A row whose titles have not come yet: a skeleton, with nothing to focus, until focus comes near and loads it. */
@Composable
private fun WaitingRow(row: RowUi, modifier: Modifier = Modifier) {
    Column(modifier.testTag("row:${row.key}")) {
        Heading(row.heading)
        SkeletonRow(
            CardKind.Poster,
            CardKind.Poster.tvWidth,
            VelvetSpacing.tvEdge,
            Modifier.padding(top = VelvetSpacing.tvRowHeadingGap),
            withHeading = false,
        )
    }
}

/** Marks the card that had focus when the screen was last here, so focus can go back to it. */
private fun Modifier.restoreTarget(key: String, restoreKey: String?, requester: FocusRequester): Modifier =
    if (key == restoreKey) focusRequester(requester) else this

/** A row's heading (`.vv-sec`), 48 dp in, with its [count] in DM Mono where the mock gives one. */
@Composable
private fun Heading(text: String, count: String? = null) {
    SectionHeader(text, Modifier.padding(horizontal = VelvetSpacing.tvEdge), count = count)
}
