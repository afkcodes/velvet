package codes.afk.velvet.feature.library.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SectionHeadingLine
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.GlassSegments
import codes.afk.velvet.core.designsystem.phone.Segment
import codes.afk.velvet.core.designsystem.phone.SegmentsSurface
import codes.afk.velvet.core.designsystem.phone.phoneCardHeight
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.core.designsystem.theme.mockHeight
import codes.afk.velvet.core.ui.PhoneContinueCard
import codes.afk.velvet.core.ui.toSubject
import codes.afk.velvet.feature.library.LibraryActions
import codes.afk.velvet.feature.library.LibraryContent
import codes.afk.velvet.feature.library.LibraryFilter
import codes.afk.velvet.feature.library.LibraryUiState
import codes.afk.velvet.feature.library.R
import codes.afk.velvet.feature.library.ui.label
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

// `.ptl`: the title 18 dp under the status bar. `.bar2`: 14 dp under it, the choice at the left, the order at the
// right.
private val HeadingTop = 18.dp
private val BarTop = 14.dp

/** The least space between the choice and the order, which shortens before the choice does. */
private val BarGap = 12.dp
private val SortGap = 4.dp
private val SortGlyph = 16.dp

// `.sec` and `.rail`: 32 dp above a heading, 14 dp from it to what it heads, 12 dp between stills.
private val SectionTop = 32.dp
private val RailTop = 14.dp
private val RailGap = 12.dp

// `.nores` words for an empty list: 8 dp under their title.
private val EmptyGap = 8.dp

// `.badge-new`: 6 dp in from the poster's corner, 18 tall, 6 dp each side, fully round.
private val TagInset = 6.dp
private val TagHeight = 18.dp
private val TagPadding = 6.dp
private val TagShape = RoundedCornerShape(9.dp)

/** Everything above My List's posters: the title, the choice and the order, Continue Watching, My List's heading. */
@Composable
internal fun LibraryHeader(state: LibraryUiState, actions: LibraryActions, stage: Backdrop) {
    val typography = VelvetTheme.typography
    Column(Modifier.fillMaxWidth()) {
        BasicText(
            stringResource(R.string.library_title),
            Modifier.windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = HeadingTop)
                .cssLineBox(typography.pageHeading),
            style = typography.pageHeading,
        )
        Bar(state, actions, stage)
        if (state.continueWatching.isNotEmpty()) ContinueRow(state, actions)
        // My List's posters start 14 dp under its heading: the whole block is the mock's height.
        Row(
            Modifier.fillMaxWidth().mockHeight(SectionTop + SectionHeadingLine + RailTop).padding(top = SectionTop),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BasicText(
                stringResource(R.string.library_my_list),
                Modifier.alignByBaseline(),
                style = typography.sectionTitle,
            )
            val shown = (state.content as? LibraryContent.Loaded)?.posters?.size
            if (shown != null) {
                BasicText(
                    pluralStringResource(R.plurals.library_titles, shown, shown),
                    Modifier.alignByBaseline().testTag("library:count"),
                    style = typography.seeAll,
                )
            }
        }
    }
}

/** All / Movies / Series, and the order, which goes to the next one with a tap. */
@Composable
private fun Bar(state: LibraryUiState, actions: LibraryActions, stage: Backdrop) {
    val all = stringResource(R.string.library_all)
    val movies = stringResource(R.string.library_filter_movies)
    val series = stringResource(R.string.library_filter_series)
    val filters: ImmutableList<Segment> =
        remember(all, movies, series) {
            persistentListOf(
                Segment(LibraryFilter.All.name, all),
                Segment(LibraryFilter.Movies.name, movies),
                Segment(LibraryFilter.Series.name, series),
            )
        }
    Row(
        Modifier.fillMaxWidth().padding(top = BarTop),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The choice is always segments: it has the room it needs first, and the order shortens at large font sizes.
        GlassSegments(
            filters,
            state.filter.name,
            { actions.onSelectFilter(LibraryFilter.valueOf(it)) },
            SegmentsSurface.OnPage(stage),
            stringResource(R.string.library_show),
            Modifier.testTag("library:filter"),
        )
        Row(
            Modifier.padding(start = BarGap)
                .weight(1f, fill = false)
                .pressable(actions::onNextSort)
                .testTag("library:sort"),
            horizontalArrangement = Arrangement.spacedBy(SortGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                state.sort.label(),
                Modifier.weight(1f, fill = false),
                style = VelvetTheme.typography.detail,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            VelvetIcon(VelvetGlyph.ChevronDown, null, Modifier.size(SortGlyph), tint = VelvetColors.fg2)
        }
    }
}

/** Continue Watching: its heading and a row of stills from one edge of the screen to the other. */
@Composable
private fun ContinueRow(state: LibraryUiState, actions: LibraryActions) {
    Column(Modifier.mockHeight(SectionTop + SectionHeadingLine + RailTop + CardKind.Wide.phoneCardHeight)) {
        BasicText(
            stringResource(R.string.library_continue_watching),
            Modifier.padding(top = SectionTop),
            style = VelvetTheme.typography.sectionTitle,
        )
        LazyRow(
            Modifier.padding(top = RailTop).fullBleed().testTag("library:continue"),
            contentPadding = PaddingValues(horizontal = Gutter),
            horizontalArrangement = Arrangement.spacedBy(RailGap),
        ) {
            items(state.continueWatching, key = { it.videoId }, contentType = { "continue" }) { card ->
                PhoneContinueCard(
                    card,
                    { actions.onResume(card) },
                    Modifier.testTag("library:continue:${card.videoId}"),
                    onLongClick = { actions.onLongPress(card.toSubject()) },
                )
            }
        }
    }
}

/** Past the grid's gutters to the screen's edges: the row scrolls from one edge to the other, as the mock's does. */
private fun Modifier.fullBleed(): Modifier = layout { measurable, constraints ->
    val gutters = Gutter.roundToPx() * 2
    val row = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + gutters))
    layout(constraints.maxWidth, row.height) { row.place(-gutters / 2, 0) }
}

/** My List has nothing to show: it is empty, or the choice hides what it holds. */
@Composable
internal fun EmptyMyList(content: LibraryContent.Empty, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(modifier, verticalArrangement = Arrangement.spacedBy(EmptyGap)) {
        BasicText(
            stringResource(
                if (content.filtered) R.string.library_empty_filtered_title else R.string.library_empty_my_list_title
            ),
            style = typography.noticeTitle,
        )
        BasicText(
            stringResource(
                if (content.filtered) R.string.library_empty_filtered_body else R.string.library_empty_my_list_body
            ),
            style = typography.paragraph,
        )
    }
}

/** "NEW EP" at the top left of a poster (`.badge-new`): an episode is out after the last one watched. */
@Composable
internal fun BoxScope.NewEpisodeTag() {
    BasicText(
        stringResource(R.string.library_new_ep),
        Modifier.align(Alignment.TopStart)
            .padding(TagInset)
            .heightIn(min = TagHeight)
            .background(VelvetColors.action, TagShape)
            .padding(horizontal = TagPadding),
        style = VelvetTheme.typography.posterTag,
    )
}
