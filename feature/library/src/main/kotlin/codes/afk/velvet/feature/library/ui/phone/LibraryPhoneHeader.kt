package codes.afk.velvet.feature.library.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.SectionHeader
import codes.afk.velvet.core.designsystem.hanji.SegmentedChoice
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.EmptyState
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.core.ui.PhoneContinueCard
import codes.afk.velvet.core.ui.toSubject
import codes.afk.velvet.feature.library.LibraryActions
import codes.afk.velvet.feature.library.LibraryContent
import codes.afk.velvet.feature.library.LibraryFilter
import codes.afk.velvet.feature.library.LibraryUiState
import codes.afk.velvet.feature.library.R
import codes.afk.velvet.feature.library.ui.label
import kotlinx.collections.immutable.persistentListOf

// A tab root's title 18 dp under the status bar; the choice and the order 14 dp under it.
private val HeadingTop = 18.dp
private val BarTop = 14.dp

/** The least space between the choice and the order, which shortens before the choice does. */
private val BarGap = 12.dp
private val SortGap = 4.dp
private val SortGlyph = 16.dp

// A section 32 dp under what is above it, its row 14 dp under its heading, 12 dp between stills.
private val SectionTop = 32.dp
private val RailTop = 14.dp
private val RailGap = 12.dp

/** An empty My List says so in this much of the page. */
private val MessageHeight = 360.dp

// "NEW EP" over a picture: 6 dp in from the corner, 18 tall, 6 dp each side, its own dark under a hairline.
private val TagInset = 6.dp
private val TagHeight = 18.dp
private val TagPadding = 6.dp
private val Hairline = 1.dp

/** Everything above My List's posters: the title, the choice and the order, Continue Watching, My List's heading. */
@Composable
internal fun LibraryHeader(state: LibraryUiState, actions: LibraryActions) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column(Modifier.fillMaxWidth()) {
        BasicText(
            stringResource(R.string.library_title),
            Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = HeadingTop).cssLineBox(type.display),
            style = type.display,
            color = { colors.fg },
        )
        Bar(state, actions)
        if (state.continueWatching.isNotEmpty()) ContinueRow(state, actions)
        Row(
            Modifier.fillMaxWidth().padding(top = SectionTop, bottom = RailTop),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BasicText(
                stringResource(R.string.library_my_list),
                Modifier.alignByBaseline(),
                style = type.heading,
                color = { colors.fg },
            )
            val shown = (state.content as? LibraryContent.Loaded)?.posters?.size
            if (shown != null) {
                BasicText(
                    pluralStringResource(R.plurals.library_titles, shown, shown),
                    Modifier.alignByBaseline().testTag("library:count"),
                    style = type.mono,
                    color = { colors.fgDim },
                )
            }
        }
    }
}

/** All / Movies / Series, and the order, which goes to the next one with a tap. */
@Composable
private fun Bar(state: LibraryUiState, actions: LibraryActions) {
    val all = stringResource(R.string.library_all)
    val movies = stringResource(R.string.library_filter_movies)
    val series = stringResource(R.string.library_filter_series)
    val filters = remember(all, movies, series) { persistentListOf(all, movies, series) }
    val colors = VelvetTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(top = BarTop),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The choice has the room it needs first; the order shortens at large font sizes.
        SegmentedChoice(
            filters,
            state.filter.ordinal,
            { actions.onSelectFilter(LibraryFilter.entries[it]) },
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
                style = VelvetTheme.type.meta,
                color = { colors.fgDim },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            VelvetIcon(VelvetGlyph.ChevronDown, null, Modifier.size(SortGlyph), tint = colors.fgDim)
        }
    }
}

/** Continue Watching: its heading and a row of stills from one edge of the screen to the other. */
@Composable
private fun ContinueRow(state: LibraryUiState, actions: LibraryActions) {
    Column {
        SectionHeader(stringResource(R.string.library_continue_watching), Modifier.padding(top = SectionTop))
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

/** Past the grid's gutters to the screen's edges: the row scrolls from one edge to the other. */
private fun Modifier.fullBleed(): Modifier = layout { measurable, constraints ->
    val gutters = Gutter.roundToPx() * 2
    val row = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + gutters))
    layout(constraints.maxWidth, row.height) { row.place(-gutters / 2, 0) }
}

/** My List has nothing to show: it is empty, or the choice hides what it holds. */
@Composable
internal fun EmptyMyList(content: LibraryContent.Empty, modifier: Modifier = Modifier) {
    EmptyState(
        VelvetGlyph.Library,
        stringResource(
            if (content.filtered) R.string.library_empty_filtered_title else R.string.library_empty_my_list_title
        ),
        stringResource(
            if (content.filtered) R.string.library_empty_filtered_body else R.string.library_empty_my_list_body
        ),
        modifier.height(MessageHeight),
    )
}

/**
 * "NEW EP" at the top left of a poster: an episode is out after the last one watched. Over the picture, its own dark.
 */
@Composable
internal fun BoxScope.NewEpisodeTag() {
    val colors = VelvetTheme.colors
    Box(
        Modifier.align(Alignment.TopStart).padding(TagInset).height(TagHeight).overPill(colors),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            stringResource(R.string.library_new_ep),
            Modifier.padding(horizontal = TagPadding),
            style = VelvetTheme.type.tag,
            color = { colors.onScrim },
            maxLines = 1,
        )
    }
}

/** What a control over a picture stands on: the scrim at 60 % under the words' hairline, fully round. */
private fun Modifier.overPill(colors: VelvetColorScheme): Modifier = drawWithCache {
    val corner = CornerRadius(size.height / 2f)
    val half = Hairline.toPx() / 2f
    val stroke = Stroke(Hairline.toPx())
    onDrawBehind {
        drawRoundRect(colors.over, cornerRadius = corner)
        drawRoundRect(
            colors.overLine,
            topLeft = Offset(half, half),
            size = Size(size.width - 2 * half, size.height - 2 * half),
            cornerRadius = CornerRadius(corner.x - half),
            style = stroke,
        )
    }
}
