package codes.afk.velvet.feature.detail.person.ui.phone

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.StripUnderTopBar
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.frost.rememberStripShown
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.phone.PageGlow
import codes.afk.velvet.core.designsystem.phone.PageTopBar
import codes.afk.velvet.core.designsystem.phone.Placeholder
import codes.afk.velvet.core.designsystem.phone.followPage
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.PhoneGridPoster
import codes.afk.velvet.core.ui.tabBarClearance
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.person.PersonActions
import codes.afk.velvet.feature.detail.person.PersonContent
import codes.afk.velvet.feature.detail.person.PersonUiState
import codes.afk.velvet.feature.detail.person.key
import codes.afk.velvet.feature.detail.person.ui.PersonNotice

// See all's own grid: three posters a line, 12 dp apart and 18 dp between lines, 16 dp in.
private const val COLUMNS = 3
internal val Gutter = 16.dp
private val ColumnGap = 12.dp
private val RowGap = 18.dp
private const val ART_ASPECT = 2f / 3f
private const val SKELETONS = 6
private const val HEADER = "header"

/**
 * A person's page on the phone: Back of frost over the page; their picture, name and a few words about them; then the
 * films and shows they were in, three a line. It belongs to the tab it was opened on, whose tab bar stays over it.
 */
@Composable
internal fun PersonPhoneScreen(state: PersonUiState, actions: PersonActions, modifier: Modifier = Modifier) {
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        val grid = rememberLazyGridState()
        val page = rememberBackdrop()
        val stage = rememberBackdrop()
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:person")) {
            Box(Modifier.fillMaxSize().backdropSource(page)) {
                PageGlow(Modifier.followPage { grid.headerScroll() }.backdropSource(stage))
                PersonGrid(state, actions, grid)
                (state.content as? PersonContent.Failed)?.let { PersonFailed(it, actions, stage) }
            }
            StatusBarStrip(
                page,
                shown = rememberStripShown { grid.headerScroll() ?: Int.MAX_VALUE },
                below = StripUnderTopBar,
            )
            PageTopBar(stringResource(R.string.detail_back), actions::onBack, page, Modifier.testTag("person:top"))
            PersonNotice(
                state.problem,
                actions,
                Modifier.align(Alignment.BottomCenter).padding(bottom = tabBarClearance()),
            )
        }
    }
}

/** How far the page has moved while its header is on screen; null once the header has gone. */
private fun LazyGridState.headerScroll(): Int? = if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset else null

@Composable
private fun PersonGrid(state: PersonUiState, actions: PersonActions, grid: LazyGridState) {
    val arrived = rememberArrivedAfter(state.content == PersonContent.Loading)
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = Modifier.fillMaxSize().testTag("person:grid"),
        state = grid,
        contentPadding = PaddingValues(horizontal = Gutter),
        horizontalArrangement = Arrangement.spacedBy(ColumnGap),
    ) {
        item(key = HEADER, span = { GridItemSpan(COLUMNS) }, contentType = HEADER) { PersonHeader(state) }
        titles(state, actions, arrived)
        item(key = "end", span = { GridItemSpan(COLUMNS) }, contentType = "end") {
            Spacer(Modifier.height(tabBarClearance()))
        }
    }
}

private fun LazyGridScope.titles(state: PersonUiState, actions: PersonActions, arrived: Boolean) {
    when (val content = state.content) {
        is PersonContent.Failed -> Unit
        PersonContent.Loading ->
            items(SKELETONS, key = { "skeleton$it" }, contentType = { "skeleton" }) {
                Placeholder(Modifier.padding(bottom = RowGap).fillMaxWidth().aspectRatio(ART_ASPECT), VelvetShapes.art)
            }
        is PersonContent.Loaded -> {
            val fadeIn = if (arrived) Arrives.fade<Float>() else null
            items(content.titles, key = { it.key }, contentType = { "poster" }) { title ->
                PhoneGridPoster(
                    title.poster,
                    title.name,
                    title.year?.toString(),
                    { actions.onOpen(title) },
                    Modifier.animateItem(fadeIn, null, null)
                        .padding(bottom = RowGap)
                        .testTag("person:title:${title.key}"),
                    busy = title == state.opening,
                )
            }
        }
    }
}
