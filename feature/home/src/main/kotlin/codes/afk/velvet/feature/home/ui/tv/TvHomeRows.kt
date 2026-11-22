package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCardRow
import codes.afk.velvet.core.ui.TvContinueCard
import codes.afk.velvet.core.ui.TvPosterCard
import codes.afk.velvet.core.ui.TvRows
import codes.afk.velvet.core.ui.TvRowsState
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.RowItem
import codes.afk.velvet.feature.home.RowUi

/** The stack of rows under the hero: continue watching, then the catalogs. */
@Composable
internal fun TvHomeRows(
    content: HomeContent.Loaded,
    state: TvRowsState,
    actions: HomeActions,
    targets: RowFocusTargets,
    restoreKey: String?,
    topInset: Dp,
    modifier: Modifier = Modifier,
) {
    val items = content.items
    TvRows(
        rowCount = items.size,
        rowKey = { items[it].key },
        state = state,
        topInset = topInset,
        navRequester = targets.nav,
        contentRequester = targets.content,
        modifier = modifier.testTag("home:rows"),
    ) { index ->
        val first = if (index == 0) targets.firstRow else null
        when (val item = items[index]) {
            is RowItem.Continue -> ContinueRow(item, actions, first, targets.restore, restoreKey)
            is RowItem.Catalog -> CatalogRow(item.row, actions, first, targets.restore, restoreKey)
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
) {
    val cards = item.cards
    TvCardRow(
        count = cards.size,
        key = { cards[it].videoId },
        modifier = Modifier.testTag("row:continue"),
        kind = CardKind.Wide,
        focusRequester = first,
        heading = { Heading(stringResource(R.string.home_continue_watching), cards.size.toString()) },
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
) {
    val titles = row.titles
    TvCardRow(
        count = titles.size,
        key = { titles[it].id },
        modifier = Modifier.testTag("row:${row.key}"),
        focusRequester = first,
        heading = { Heading(row.heading, row.source) },
    ) { index ->
        val title = titles[index]
        // The last title coming into view is the signal to fetch the page after it.
        if (index == titles.lastIndex && row.canLoadMore) {
            LaunchedEffect(row.key, titles.size) { actions.onLoadMore(row.key) }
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

/** Marks the card that had focus when the screen was last here, so focus can go back to it. */
private fun Modifier.restoreTarget(key: String, restoreKey: String?, requester: FocusRequester): Modifier =
    if (key == restoreKey) focusRequester(requester) else this

@Composable
private fun Heading(text: String, small: String) {
    val typography = VelvetTheme.typography
    Row(
        Modifier.padding(horizontal = VelvetSpacing.tvEdge),
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        verticalAlignment = Alignment.Bottom,
    ) {
        BasicText(text, style = typography.titleLarge)
        BasicText(small.uppercase(), style = typography.label)
    }
}
