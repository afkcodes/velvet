package codes.afk.velvet.feature.library.ui.phone

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.frost.rememberStripShown
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.phone.PageGlow
import codes.afk.velvet.core.designsystem.phone.Placeholder
import codes.afk.velvet.core.designsystem.phone.followPage
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.CardMenuSheet
import codes.afk.velvet.core.ui.PhoneGridArtTile
import codes.afk.velvet.core.ui.tabBarClearance
import codes.afk.velvet.feature.library.LibraryActions
import codes.afk.velvet.feature.library.LibraryContent
import codes.afk.velvet.feature.library.LibraryPoster
import codes.afk.velvet.feature.library.LibraryUiState
import codes.afk.velvet.feature.library.art
import codes.afk.velvet.feature.library.toSubject

/** `.grid3v`: three tiles a line, 12 dp apart, 18 dp between lines; each picture 2:3. */
private const val COLUMNS = 3
internal val Gutter = 16.dp
private val ColumnGap = 12.dp
private val RowGap = 18.dp
private const val ART_ASPECT = 2f / 3f
private const val SKELETONS = 9
private const val HEADER_KEY = "header"
private const val CARD_TYPE = "art"

/**
 * The Library on the phone, the mock's `library.html`: the page's title, All / Movies / Series and the order, then
 * Continue Watching as a row of stills and My List as a grid of the titles' tiles, three a line, each with its "NEW EP"
 * tag when an episode is out after the last one watched. Everything above the grid is its first item, so the page's
 * glow (which its glass reads) moves with it for as long as it can be seen. The grid scrolls under the app's tab bar. A
 * long press on a still or a tile raises its menu as the sheet ([CardMenuSheet]), which offers taking a title off My
 * List.
 */
@Composable
internal fun LibraryPhoneScreen(state: LibraryUiState, actions: LibraryActions, modifier: Modifier = Modifier) {
    val arrived = rememberArrivedAfter(state.content == LibraryContent.Loading)
    CardMenuSheet(state.menu, actions::onMenuAction, actions::onDismissMenu)
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        val grid = rememberLazyGridState()
        val page = rememberBackdrop()
        val stage = rememberBackdrop()
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:library")) {
            Box(Modifier.fillMaxSize().backdropSource(page)) {
                PageGlow(Modifier.followPage { grid.headerScroll() }.backdropSource(stage))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(COLUMNS),
                    modifier = Modifier.fillMaxSize().testTag("library:grid"),
                    state = grid,
                    contentPadding = PaddingValues(horizontal = Gutter),
                    horizontalArrangement = Arrangement.spacedBy(ColumnGap),
                ) {
                    item(key = HEADER_KEY, span = { GridItemSpan(COLUMNS) }, contentType = HEADER_KEY) {
                        LibraryHeader(state, actions, stage)
                    }
                    myList(state, actions, if (arrived) Arrives.fade() else null)
                    item(key = "end", span = { GridItemSpan(COLUMNS) }, contentType = "end") {
                        Spacer(Modifier.height(tabBarClearance()))
                    }
                }
            }
            StatusBarStrip(page, shown = rememberStripShown { grid.headerScroll() ?: Int.MAX_VALUE })
        }
    }
}

/** How far the page has moved while its header is on screen; null once the header has gone. */
private fun LazyGridState.headerScroll(): Int? = if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset else null

private fun LazyGridScope.myList(state: LibraryUiState, actions: LibraryActions, fadeIn: FiniteAnimationSpec<Float>?) {
    when (val content = state.content) {
        LibraryContent.Loading ->
            items(SKELETONS, key = { "skeleton$it" }, contentType = { "skeleton" }) {
                Placeholder(
                    Modifier.padding(bottom = RowGap).fillMaxWidth().aspectRatio(ART_ASPECT),
                    VelvetShapes.art,
                )
            }
        is LibraryContent.Empty ->
            item(key = "empty", span = { GridItemSpan(COLUMNS) }, contentType = "empty") {
                EmptyMyList(content, Modifier.testTag("library:empty"))
            }
        is LibraryContent.Loaded ->
            items(content.posters, key = { it.key }, contentType = { CARD_TYPE }) { poster ->
                Poster(poster, actions, Modifier.animateItem(fadeIn, null, null))
            }
    }
}

@Composable
private fun Poster(poster: LibraryPoster, actions: LibraryActions, modifier: Modifier = Modifier) {
    PhoneGridArtTile(
        art = poster.art,
        onClick = { actions.onOpen(poster) },
        modifier = modifier.padding(bottom = RowGap).testTag("library:poster:${poster.id}"),
        onLongClick = { actions.onLongPress(poster.toSubject(inContinue = false)) },
        // What the viewer was in resumes; anything else opens its page, and its art flies there.
        flight = if (poster.videoId == null) FlightKey(poster.type.value, poster.id) else null,
    ) {
        if (poster.tags.newEpisode) NewEpisodeTag()
    }
}
