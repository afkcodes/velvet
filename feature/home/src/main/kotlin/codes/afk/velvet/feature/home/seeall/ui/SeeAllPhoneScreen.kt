package codes.afk.velvet.feature.home.seeall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.data.toSubject
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.StripUnderTopBar
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.frost.rememberStripShown
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.phone.EmptyState
import codes.afk.velvet.core.designsystem.phone.GlassPillButton
import codes.afk.velvet.core.designsystem.phone.PageGlow
import codes.afk.velvet.core.designsystem.phone.PageTopBar
import codes.afk.velvet.core.designsystem.phone.Placeholder
import codes.afk.velvet.core.designsystem.phone.followPage
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.CardMenuSheet
import codes.afk.velvet.core.ui.PhoneGridArtTile
import codes.afk.velvet.core.ui.art
import codes.afk.velvet.core.ui.flightKey
import codes.afk.velvet.core.ui.tabBarClearance
import codes.afk.velvet.core.ui.year
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.seeall.SeeAllActions
import codes.afk.velvet.feature.home.seeall.SeeAllContent
import codes.afk.velvet.feature.home.seeall.SeeAllUiState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

/** `.grid3s`: three posters a line, 12 dp apart, 18 dp between lines; each picture 176 dp tall. */
// `.grid3v`: three tiles a line, 12 dp apart and 18 dp between lines, 2:3.
private const val COLUMNS = 3
internal val Gutter = 16.dp
private val ColumnGap = 12.dp
private val RowGap = 18.dp
private const val ART_ASPECT = 2f / 3f
private const val SKELETONS = 12
private const val HEADER_KEY = "header"

/**
 * One catalog in full on the phone, the mock's `m-seeall.html`: Back of frost over the page, the catalog's name and
 * add-on, its genres as chips (All first, unless the add-on lists the catalog only by genre), then its titles three a
 * line, the next page asked for as the last lines come into view. It is opened over Home and keeps its tab bar, which
 * the grid scrolls under. A long press on a poster raises its menu as the sheet ([CardMenuSheet]).
 */
@Composable
internal fun SeeAllPhoneScreen(state: SeeAllUiState, actions: SeeAllActions, modifier: Modifier = Modifier) {
    CardMenuSheet(state.menu, actions::onMenuAction, actions::onDismissMenu)
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        val grid = rememberLazyGridState()
        val page = rememberBackdrop()
        val stage = rememberBackdrop()
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:seeall")) {
            Box(Modifier.fillMaxSize().backdropSource(page)) {
                PageGlow(Modifier.followPage { grid.headerScroll() }.backdropSource(stage))
                when (state.content) {
                    SeeAllContent.Loading,
                    is SeeAllContent.Loaded -> TitlesGrid(state, actions, grid, stage)
                    else -> Message(state, actions, stage)
                }
            }
            StatusBarStrip(
                page,
                shown = rememberStripShown { grid.headerScroll() ?: Int.MAX_VALUE },
                below = StripUnderTopBar,
            )
            PageTopBar(stringResource(R.string.see_all_back), actions::onBack, page, Modifier.testTag("seeall:top"))
        }
    }
}

/** How far the page has moved while its header is on screen; null once the header has gone. */
private fun LazyGridState.headerScroll(): Int? = if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset else null

@Composable
private fun TitlesGrid(state: SeeAllUiState, actions: SeeAllActions, grid: LazyGridState, stage: Backdrop) {
    val arrived = rememberArrivedAfter(state.content == SeeAllContent.Loading)
    // The header is the grid's first item: the titles' own index is one less.
    LaunchedEffect(grid, actions) {
        snapshotFlow { grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.minus(1) }
            .filterNotNull()
            .distinctUntilChanged()
            .collect(actions::onVisible)
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = Modifier.fillMaxSize().testTag("seeall:grid"),
        state = grid,
        contentPadding = PaddingValues(horizontal = Gutter),
        horizontalArrangement = Arrangement.spacedBy(ColumnGap),
    ) {
        item(key = HEADER_KEY, span = { GridItemSpan(COLUMNS) }, contentType = HEADER_KEY) {
            SeeAllHeader(state, actions, stage)
        }
        titles(state.content, actions, arrived)
        item(key = "end", span = { GridItemSpan(COLUMNS) }, contentType = "end") {
            Spacer(Modifier.height(tabBarClearance()))
        }
    }
}

private fun LazyGridScope.titles(content: SeeAllContent, actions: SeeAllActions, arrived: Boolean) {
    when (content) {
        is SeeAllContent.Loaded -> {
            val fadeIn = if (arrived) Arrives.fade<Float>() else null
            items(content.titles, key = { it.id }, contentType = { "art" }) { title ->
                PhoneGridArtTile(
                    art = title.art,
                    caption = title.year,
                    onClick = { actions.onOpen(title) },
                    onLongClick = { actions.onLongPress(title.toSubject()) },
                    modifier =
                        Modifier.animateItem(fadeIn, null, null)
                            .padding(bottom = RowGap)
                            .testTag("seeall:title:${title.id}"),
                    flight = title.flightKey,
                )
            }
            if (content.moreFailed) {
                item(key = "more", span = { GridItemSpan(COLUMNS) }, contentType = "more") { MoreFailed(actions) }
            }
        }
        else ->
            items(SKELETONS, key = { "skeleton$it" }, contentType = { "skeleton" }) {
                Placeholder(Modifier.padding(bottom = RowGap).fillMaxWidth().aspectRatio(ART_ASPECT), VelvetShapes.art)
            }
    }
}

/** The next page did not come: the grid keeps what it has, and offers to ask again. */
@Composable
private fun MoreFailed(actions: SeeAllActions) {
    Box(Modifier.fillMaxWidth().padding(bottom = RowGap), contentAlignment = Alignment.Center) {
        GlassPillButton(
            stringResource(R.string.see_all_more_failed),
            VelvetGlyph.Refresh,
            actions::onRetry,
            null,
            Modifier.testTag("seeall:more"),
        )
    }
}

/** The catalog is gone, did not answer, or has nothing: its name, then one calm sentence and the way on. */
@Composable
private fun Message(state: SeeAllUiState, actions: SeeAllActions, stage: Backdrop) {
    Column(Modifier.fillMaxSize()) {
        SeeAllHeader(state, actions, stage, Modifier.padding(horizontal = Gutter))
        val (title, body) =
            when (state.content) {
                SeeAllContent.Gone -> R.string.see_all_gone_title to R.string.see_all_gone_body
                SeeAllContent.Failed -> R.string.see_all_failed_title to R.string.see_all_failed_body
                else -> R.string.see_all_empty_title to R.string.see_all_empty_body
            }
        EmptyState(
            if (state.content == SeeAllContent.Failed) VelvetGlyph.Offline else VelvetGlyph.Movies,
            stringResource(title),
            stringResource(body),
            stage,
            Modifier.weight(1f).testTag("seeall:message"),
        ) {
            if (state.content == SeeAllContent.Failed) {
                GlassPillButton(
                    stringResource(R.string.home_retry),
                    VelvetGlyph.Refresh,
                    actions::onRetry,
                    stage,
                    Modifier.testTag("seeall:retry"),
                )
            }
        }
    }
}
