package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.data.artKey
import codes.afk.velvet.core.data.lacksArt
import codes.afk.velvet.core.data.toSubject
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.hanji.SectionHeader
import codes.afk.velvet.core.designsystem.phone.phoneCardHeight
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.mockHeight
import codes.afk.velvet.core.ui.PhoneArtTile
import codes.afk.velvet.core.ui.PhoneContinueCard
import codes.afk.velvet.core.ui.art
import codes.afk.velvet.core.ui.toSubject
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.RowItem
import codes.afk.velvet.feature.home.RowUi
import codes.afk.velvet.feature.home.ui.SkeletonRow

private const val CONTINUE_TYPE = "continue"
private const val ART_TYPE = "art"

// `.ph-sec` and `.ph-rail`: 24 dp above a heading (16 on the light paper), 14 from it to the cards, the 20 dp gutter,
// 12 between cards.
internal val SectionTop = 24.dp
internal val PaperSectionTop = 16.dp
private val HeadingLine = 24.dp
private val RailTop = 14.dp
private val CardGap = Arrangement.spacedBy(12.dp)
private val RailPadding = PaddingValues(horizontal = VelvetSpacing.gutter)

/**
 * A section of the phone's stack (`.ph-sec`): [top] of space, a heading (its title, Continue watching's count, a
 * catalog's "See all"), and a row of cards that scrolls sideways.
 */
@Composable
internal fun PhoneSection(item: RowItem, actions: HomeActions, top: Dp, modifier: Modifier = Modifier) {
    // A section on screen (or about to be) says so: the catalogs near it are loaded.
    DisposableEffect(item.key) {
        actions.onRowShown(item.key)
        onDispose { actions.onRowHidden(item.key) }
    }
    when (item) {
        is RowItem.Continue -> ContinueSection(item, actions, top, modifier)
        is RowItem.Catalog -> CatalogSection(item.row, actions, top, modifier)
    }
}

/** The lazy item type of each kind of section, so a list reuses the compositions of sections that look alike. */
internal fun RowItem.contentType(): String =
    when (this) {
        is RowItem.Continue -> CONTINUE_TYPE
        is RowItem.Catalog -> ART_TYPE
    }

/** A section exactly as tall as the mock's: its space, heading, gap and cards (see [mockHeight]). */
private fun Modifier.sectionOf(kind: CardKind, top: Dp): Modifier =
    mockHeight(top + HeadingLine + RailTop + kind.phoneCardHeight).padding(top = top)

@Composable
private fun ContinueSection(item: RowItem.Continue, actions: HomeActions, top: Dp, modifier: Modifier = Modifier) {
    Column(modifier.sectionOf(CardKind.Wide, top).testTag("row:continue")) {
        SectionHeader(
            stringResource(R.string.home_continue_watching),
            Modifier.padding(horizontal = VelvetSpacing.gutter),
            count = item.cards.size.toString(),
        )
        LazyRow(Modifier.padding(top = RailTop), contentPadding = RailPadding, horizontalArrangement = CardGap) {
            items(item.cards, key = { it.videoId }, contentType = { CONTINUE_TYPE }) { card ->
                PhoneContinueCard(
                    card,
                    onClick = { actions.onResume(card.type, card.videoId) },
                    onLongClick = { actions.onLongPress(card.toSubject()) },
                )
            }
        }
    }
}

@Composable
private fun CatalogSection(row: RowUi, actions: HomeActions, top: Dp, modifier: Modifier = Modifier) {
    val seeAll = actions.onSeeAll
    Column(modifier.sectionOf(CardKind.Poster, top).testTag("row:${row.key}")) {
        SectionHeader(
            row.heading,
            Modifier.padding(horizontal = VelvetSpacing.gutter),
            action = seeAll?.let { stringResource(R.string.home_see_all) },
            onAction = { seeAll?.invoke(row) },
        )
        if (row.isWaiting) {
            val skeleton = Modifier.padding(top = RailTop)
            SkeletonRow(
                CardKind.Poster,
                CardKind.Poster.phoneWidth,
                VelvetSpacing.gutter,
                skeleton,
                withHeading = false,
            )
        } else {
            CatalogRail(row, actions)
        }
    }
}

/** The titles of a catalog's section: a row of tiles that scrolls sideways. */
@Composable
private fun CatalogRail(row: RowUi, actions: HomeActions) {
    LazyRow(Modifier.padding(top = RailTop), contentPadding = RailPadding, horizontalArrangement = CardGap) {
        itemsIndexed(row.titles, key = { _, title -> title.id }, contentType = { _, _ -> ART_TYPE }) { index, title ->
            // The last title coming into view is the signal to fetch the page after it.
            if (index == row.titles.lastIndex && row.canLoadMore) {
                LaunchedEffect(row.key, row.titles.size) { actions.onLoadMore(row.key) }
            }
            // A tile on screen without its own art asks for it while it is here.
            if (title.lacksArt) {
                DisposableEffect(title.artKey) {
                    actions.onArtShown(title)
                    onDispose { actions.onArtHidden(title) }
                }
            }
            PhoneArtTile(
                title,
                onClick = { actions.onOpenTitle(title.type, title.id, title.art.cover) },
                onLongClick = { actions.onLongPress(title.toSubject()) },
            )
        }
    }
}
