package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.ui.PhoneContinueCard
import codes.afk.velvet.core.ui.PhonePosterCard
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.RowItem
import codes.afk.velvet.feature.home.RowUi

private const val CONTINUE_TYPE = "continue"
private const val POSTER_TYPE = "poster"

/** A row of the phone's stack: a heading and a row of cards that scrolls sideways. */
@Composable
internal fun PhoneSection(item: RowItem, actions: HomeActions, modifier: Modifier = Modifier) {
    when (item) {
        is RowItem.Continue -> ContinueSection(item, actions, modifier)
        is RowItem.Catalog -> CatalogSection(item.row, actions, modifier)
    }
}

/** The lazy item type of each kind of row, so a list reuses the compositions of rows that look alike. */
internal fun RowItem.contentType(): String =
    when (this) {
        is RowItem.Continue -> CONTINUE_TYPE
        is RowItem.Catalog -> POSTER_TYPE
    }

private val SideGutter = PaddingValues(horizontal = VelvetSpacing.xl)
private val CardGap = Arrangement.spacedBy(12.dp)
private val HeadingGutter = Modifier.padding(horizontal = VelvetSpacing.xl)

/**
 * The mockup leaves 16 dp more after Continue Watching, whose cards end in two lines of text, than after a poster row.
 */
private val ContinueTail = 16.dp

@Composable
private fun ContinueSection(item: RowItem.Continue, actions: HomeActions, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(bottom = ContinueTail).testTag("row:continue"),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
    ) {
        SectionHeader(stringResource(R.string.home_continue_watching), HeadingGutter)
        LazyRow(contentPadding = SideGutter, horizontalArrangement = CardGap) {
            items(item.cards, key = { it.videoId }, contentType = { CONTINUE_TYPE }) { card ->
                PhoneContinueCard(card, onClick = { actions.onResume(card.type, card.videoId) })
            }
        }
    }
}

@Composable
private fun CatalogSection(row: RowUi, actions: HomeActions, modifier: Modifier = Modifier) {
    val seeAll = actions.onSeeAll
    Column(modifier.testTag("row:${row.key}"), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        SectionHeader(
            row.heading,
            HeadingGutter,
            seeAllLabel = stringResource(R.string.home_see_all),
            onSeeAll = seeAll?.let { { it(row) } },
        )
        LazyRow(contentPadding = SideGutter, horizontalArrangement = CardGap) {
            itemsIndexed(row.titles, key = { _, title -> title.id }, contentType = { _, _ -> POSTER_TYPE }) {
                index,
                title ->
                // The last title coming into view is the signal to fetch the page after it.
                if (index == row.titles.lastIndex && row.canLoadMore) {
                    LaunchedEffect(row.key, row.titles.size) { actions.onLoadMore(row.key) }
                }
                PhonePosterCard(title, onClick = { actions.onOpenTitle(title.type, title.id) })
            }
        }
    }
}
