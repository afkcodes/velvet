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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.data.toSubject
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.phone.phoneCardHeight
import codes.afk.velvet.core.ui.PhoneContinueCard
import codes.afk.velvet.core.ui.PhonePosterCard
import codes.afk.velvet.core.ui.toSubject
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.RowItem
import codes.afk.velvet.feature.home.RowUi

private const val CONTINUE_TYPE = "continue"
private const val POSTER_TYPE = "poster"

// `.sec` and `.rail` in the mock: 32 dp above a heading, 14 dp from it to the cards, 16 dp gutters, 12 dp between
// cards.
internal val SectionTop = 32.dp
private val RailTop = 14.dp

/** The section title's line, 22/26. */
private val HeadingLine = 26.dp
private val Gutter = 16.dp
private val CardGap = Arrangement.spacedBy(12.dp)
private val RailPadding = PaddingValues(horizontal = Gutter)

/** A section of the phone's stack: 32 dp of space, a heading, and a row of cards that scrolls sideways. */
@Composable
internal fun PhoneSection(item: RowItem, actions: HomeActions, modifier: Modifier = Modifier) {
    when (item) {
        is RowItem.Continue -> ContinueSection(item, actions, modifier)
        is RowItem.Catalog -> CatalogSection(item.row, actions, modifier)
    }
}

/** The lazy item type of each kind of section, so a list reuses the compositions of sections that look alike. */
internal fun RowItem.contentType(): String =
    when (this) {
        is RowItem.Continue -> CONTINUE_TYPE
        is RowItem.Catalog -> POSTER_TYPE
    }

/**
 * A section exactly as tall as the mock's (its space, heading, gap and cards), rounded to pixels once: each line
 * rounded on its own would add a pixel here and there, and a dp by the third section.
 */
private fun Modifier.sectionOf(kind: CardKind): Modifier = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(maxHeight = Constraints.Infinity))
    // Laid out at the mock's height; the content keeps its own, so a last line a pixel taller is never cut.
    layout(content.width, (SectionTop + HeadingLine + RailTop + kind.phoneCardHeight).roundToPx()) {
        content.place(0, 0)
    }
}
    .padding(top = SectionTop)

@Composable
private fun ContinueSection(item: RowItem.Continue, actions: HomeActions, modifier: Modifier = Modifier) {
    Column(modifier.sectionOf(CardKind.Wide).testTag("row:continue")) {
        SectionHeader(stringResource(R.string.home_continue_watching), Modifier.padding(horizontal = Gutter))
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
private fun CatalogSection(row: RowUi, actions: HomeActions, modifier: Modifier = Modifier) {
    val seeAll = actions.onSeeAll
    Column(modifier.sectionOf(CardKind.Poster).testTag("row:${row.key}")) {
        SectionHeader(
            row.heading,
            Modifier.padding(horizontal = Gutter),
            seeAllLabel = stringResource(R.string.home_see_all),
            onSeeAll = seeAll?.let { { it(row) } },
        )
        LazyRow(Modifier.padding(top = RailTop), contentPadding = RailPadding, horizontalArrangement = CardGap) {
            itemsIndexed(row.titles, key = { _, title -> title.id }, contentType = { _, _ -> POSTER_TYPE }) {
                index,
                title ->
                // The last title coming into view is the signal to fetch the page after it.
                if (index == row.titles.lastIndex && row.canLoadMore) {
                    LaunchedEffect(row.key, row.titles.size) { actions.onLoadMore(row.key) }
                }
                PhonePosterCard(
                    title,
                    onClick = { actions.onOpenTitle(title.type, title.id, title.poster) },
                    onLongClick = { actions.onLongPress(title.toSubject()) },
                )
            }
        }
    }
}
