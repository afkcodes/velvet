package codes.afk.velvet.feature.library.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.hanji.TvSegmentedChoice
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.EmptyState
import codes.afk.velvet.core.designsystem.phone.Placeholder
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.core.ui.TvGridPoster
import codes.afk.velvet.core.ui.TvTopBar
import codes.afk.velvet.feature.library.LibraryActions
import codes.afk.velvet.feature.library.LibraryContent
import codes.afk.velvet.feature.library.LibraryList
import codes.afk.velvet.feature.library.LibraryPoster
import codes.afk.velvet.feature.library.LibraryUiState
import codes.afk.velvet.feature.library.R
import codes.afk.velvet.feature.library.of
import codes.afk.velvet.feature.library.ui.PosterTagsOverlay
import codes.afk.velvet.feature.library.ui.body
import codes.afk.velvet.feature.library.ui.label
import codes.afk.velvet.feature.library.ui.title
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private val NavTop = 19.dp
private val BarTop = 84.dp
private val GridTop = 140.dp
private val BarGap = VelvetSpacing.s3
private val ColumnGap = 18.dp
private val RowGap = 22.dp
private const val COLUMNS = 6
private const val SKELETONS = 12
private const val POSTER_ASPECT = 2f / 3f

/** An empty list says so in this much of the screen under its bar. */
private val MessageHeight = 320.dp

/**
 * The Library on TV, in Hanji: the top bar, the three lists as a segmented choice with their counts (and the filter and
 * the order at the right as pills), then six columns of posters, on the paper. Focus starts on the first poster; Up
 * from the first row goes to the lists and from there to the top bar; Down from the top bar returns to the list it left
 * from.
 */
@Composable
internal fun LibraryTvScreen(
    state: LibraryUiState,
    destinations: ImmutableList<TopDestination>,
    actions: LibraryActions,
    onSelect: (TopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Tv) {
        val nav = remember { FocusRequester() }
        val lists = remember { FocusRequester() }
        val first = remember { FocusRequester() }
        val loaded = state.content is LibraryContent.Loaded
        LaunchedEffect(loaded) {
            // The grid is laid out a frame after this screen composes: one frame later there is a poster to focus.
            withFrameNanos {}
            if (loaded) first.requestFocus() else lists.requestFocus()
        }
        Box(modifier.fillMaxSize().background(VelvetTheme.colors.bg).testTag("screen:library")) {
            Bar(state, actions, lists, nav, Modifier.padding(top = BarTop))
            Grid(state, actions, first, Modifier.padding(top = GridTop))
            TvTopBar(
                brand = stringResource(R.string.library_brand),
                destinations = destinations,
                current = TopDestination.Library,
                onSelect = onSelect,
                navRequester = nav,
                contentRequester = lists,
                modifier = Modifier.padding(top = NavTop),
            )
        }
    }
}

/**
 * Watchlist, Continue and Watched with how many each holds, the chosen one in the accent's tint; and at the right the
 * filter and the order, each going to the next one with OK. Focus coming back to the lists lands on the one it left.
 */
@Composable
private fun Bar(
    state: LibraryUiState,
    actions: LibraryActions,
    lists: FocusRequester,
    nav: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val names = LibraryList.entries.map { it.label() }
    val choices =
        remember(names, state.counts) {
            LibraryList.entries
                .mapIndexed { index, list -> "${names[index]} ${state.counts.of(list)}" }
                .toImmutableList()
        }
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = VelvetSpacing.tvEdge)
            // Up from the bar goes to the page the user is on in the top bar, not to whatever is nearest.
            .onPreviewKeyEvent { event -> event.isUp() && nav.requestFocus() },
        horizontalArrangement = Arrangement.spacedBy(BarGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvSegmentedChoice(
            choices,
            state.list.ordinal,
            { actions.onSelectList(LibraryList.entries[it]) },
            Modifier.focusRequester(lists).focusRestorer().testTag("library:lists"),
        )
        Box(Modifier.weight(1f))
        TvPillButton(
            state.filter.label(),
            actions::onNextFilter,
            Modifier.testTag("library:filter"),
            kind = ButtonKind.Secondary,
        )
        TvPillButton(
            state.sort.label(),
            actions::onNextSort,
            Modifier.testTag("library:sort"),
            kind = ButtonKind.Secondary,
        )
    }
}

@Composable
private fun Grid(state: LibraryUiState, actions: LibraryActions, first: FocusRequester, modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = modifier.fillMaxSize().testTag("library:grid"),
        contentPadding = PaddingValues(horizontal = VelvetSpacing.tvEdge, vertical = VelvetSpacing.s6),
        horizontalArrangement = Arrangement.spacedBy(ColumnGap),
        verticalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        cells(state, actions, first)
    }
}

private fun LazyGridScope.cells(state: LibraryUiState, actions: LibraryActions, first: FocusRequester) {
    when (val content = state.content) {
        LibraryContent.Loading ->
            items(SKELETONS, key = { "skeleton$it" }, contentType = { "skeleton" }) {
                Placeholder(Modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT), VelvetShapes.sm)
            }
        is LibraryContent.Empty ->
            item(key = "empty", span = { GridItemSpan(COLUMNS) }, contentType = "empty") {
                EmptyState(
                    VelvetGlyph.Library,
                    content.title(),
                    content.body(),
                    Modifier.height(MessageHeight).testTag("library:empty"),
                )
            }
        is LibraryContent.Loaded ->
            items(content.posters, key = { it.key }, contentType = { "poster" }) { poster ->
                val isFirst = poster == content.posters.first()
                Poster(poster, state.list, actions, if (isFirst) Modifier.focusRequester(first) else Modifier)
            }
    }
}

@Composable
private fun Poster(
    poster: LibraryPoster,
    list: LibraryList,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
) {
    TvGridPoster(
        poster = poster.poster,
        name = poster.name,
        caption = poster.name,
        onClick = { actions.onOpen(poster) },
        modifier = modifier.testTag("library:poster:${poster.id}"),
        onLongClick = if (list == LibraryList.Watchlist) ({ actions.onRemoveFromWatchlist(poster) }) else null,
    ) {
        PosterTagsOverlay(poster.tags)
    }
}

private fun KeyEvent.isUp(): Boolean = type == KeyEventType.KeyDown && key == Key.DirectionUp
