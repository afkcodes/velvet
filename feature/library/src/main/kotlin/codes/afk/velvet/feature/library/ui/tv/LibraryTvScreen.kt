package codes.afk.velvet.feature.library.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.TvPill
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.PageMessage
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

private val NavTop = 19.dp
private val PillsTop = 84.dp
private val GridTop = 140.dp
private const val COLUMNS = 6
private const val SKELETONS = 12

/**
 * The Library on TV (design/marquee/m-library-tv.html): the top bar, the three lists as pills with their counts (and
 * the filter and the order at the right), then six columns of posters, focused by size and shadow. Focus starts on the
 * first poster; Up from the first row goes to the pills and from there to the top bar; Down from the top bar returns to
 * the pills.
 */
@Composable
internal fun LibraryTvScreen(
    state: LibraryUiState,
    destinations: ImmutableList<TopDestination>,
    actions: LibraryActions,
    onSelect: (TopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Tv, VelvetTheme.focusStyle) {
        val nav = remember { FocusRequester() }
        val pills = remember { FocusRequester() }
        val first = remember { FocusRequester() }
        val loaded = state.content is LibraryContent.Loaded
        LaunchedEffect(loaded) {
            // The grid is laid out a frame after this screen composes: one frame later there is a poster to focus.
            withFrameNanos {}
            if (loaded) first.requestFocus() else pills.requestFocus()
        }
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:library")) {
            Pills(state, actions, pills, nav, Modifier.padding(top = PillsTop))
            Grid(state, actions, first, Modifier.padding(top = GridTop))
            TvTopBar(
                brand = stringResource(R.string.library_brand),
                destinations = destinations,
                current = TopDestination.Library,
                onSelect = onSelect,
                navRequester = nav,
                contentRequester = pills,
                modifier = Modifier.padding(top = NavTop),
            )
        }
    }
}

@Composable
private fun Pills(
    state: LibraryUiState,
    actions: LibraryActions,
    selected: FocusRequester,
    nav: FocusRequester,
    modifier: Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = VelvetSpacing.tvEdge)
            // Up from the pills goes to the page the user is on in the top bar, not to whatever is nearest.
            .onPreviewKeyEvent { event -> event.isUp() && nav.requestFocus() },
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.sm),
    ) {
        LibraryList.entries.forEach { list ->
            val isCurrent = state.list == list
            TvPill(
                text = list.label(),
                selected = isCurrent,
                onClick = { actions.onSelectList(list) },
                modifier =
                    Modifier.testTag("library:${list.name}")
                        .then(if (isCurrent) Modifier.focusRequester(selected) else Modifier),
                count = state.counts.of(list).toString(),
            )
        }
        Box(Modifier.weight(1f))
        TvPill(state.filter.label(), false, actions::onNextFilter, Modifier.testTag("library:filter"))
        TvPill(state.sort.label(state.list), false, actions::onNextSort, Modifier.testTag("library:sort"))
    }
}

@Composable
private fun Grid(state: LibraryUiState, actions: LibraryActions, first: FocusRequester, modifier: Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = modifier.fillMaxSize().testTag("library:grid"),
        contentPadding = PaddingValues(horizontal = VelvetSpacing.tvEdge, vertical = VelvetSpacing.xl),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        cells(state, actions, first)
    }
}

private fun LazyGridScope.cells(state: LibraryUiState, actions: LibraryActions, first: FocusRequester) {
    when (val content = state.content) {
        LibraryContent.Loading ->
            items(SKELETONS, key = { "skeleton$it" }) {
                Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).background(VelvetColors.card, VelvetShapes.art))
            }
        is LibraryContent.Empty ->
            item(key = "empty", span = { GridItemSpan(COLUMNS) }) {
                PageMessage(
                    content.title(),
                    content.body(),
                    Modifier.padding(top = VelvetSpacing.xl).testTag("library:empty"),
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
private fun Poster(poster: LibraryPoster, list: LibraryList, actions: LibraryActions, modifier: Modifier) {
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
