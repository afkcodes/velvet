package codes.afk.velvet.feature.detail.person.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.PhoneGridPoster
import codes.afk.velvet.core.ui.tabBarClearance
import codes.afk.velvet.feature.detail.person.PersonActions
import codes.afk.velvet.feature.detail.person.PersonContent
import codes.afk.velvet.feature.detail.person.PersonUiState
import codes.afk.velvet.feature.detail.person.key
import codes.afk.velvet.feature.detail.person.ui.PersonNotice
import codes.afk.velvet.feature.detail.ui.phone.TitleTopBar

// See all's own grid: three posters a line, 12 dp apart and 18 dp between lines, 20 dp in (Hanji's gutter).
private const val COLUMNS = 3
internal val PersonGutter = 20.dp
private val ColumnGap = 12.dp
private val RowGap = 18.dp
private const val ART_ASPECT = 2f / 3f
private const val SKELETONS = 6
private const val HEADER = "header"

/**
 * A person's page on the phone, with the title page's parts: Back over the page; their picture, name and a few words
 * about them; then the films and shows they were in, three a line, each in [posters] while it is composed, so the
 * poster tapped flies into the page it opens. It belongs to the tab it was opened on, whose tab bar stays over it.
 */
@Composable
internal fun PersonPhoneScreen(
    state: PersonUiState,
    actions: PersonActions,
    posters: PosterOrigins,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Phone) {
        val grid = rememberLazyGridState()
        Box(modifier.fillMaxSize().background(VelvetTheme.colors.bg).testTag("screen:person")) {
            PersonGrid(state, actions, posters, grid)
            (state.content as? PersonContent.Failed)?.let { PersonFailed(it, actions) }
            StatusBarGround(grid)
            TitleTopBar(actions::onBack, onMore = null, Modifier.testTag("person:top"), kind = ButtonKind.Secondary)
            PersonNotice(
                state.problem,
                actions,
                Modifier.align(Alignment.BottomCenter).padding(bottom = tabBarClearance()),
            )
        }
    }
}

/** The paper under the status bar once the page has moved under it. Read while drawing. */
@Composable
private fun StatusBarGround(grid: LazyGridState) {
    val ground = VelvetTheme.colors.bg
    Spacer(
        Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).drawBehind {
            if (grid.firstVisibleItemIndex > 0 || grid.firstVisibleItemScrollOffset > 0) drawRect(ground)
        }
    )
}

@Composable
private fun PersonGrid(state: PersonUiState, actions: PersonActions, posters: PosterOrigins, grid: LazyGridState) {
    val arrived = rememberArrivedAfter(state.content == PersonContent.Loading)
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = Modifier.fillMaxSize().testTag("person:grid"),
        state = grid,
        contentPadding = PaddingValues(horizontal = PersonGutter),
        horizontalArrangement = Arrangement.spacedBy(ColumnGap),
    ) {
        item(key = HEADER, span = { GridItemSpan(COLUMNS) }, contentType = HEADER) { PersonHeader(state) }
        titles(state, actions, posters, arrived)
        item(key = "end", span = { GridItemSpan(COLUMNS) }, contentType = "end") {
            Spacer(Modifier.height(tabBarClearance()))
        }
    }
}

private fun LazyGridScope.titles(
    state: PersonUiState,
    actions: PersonActions,
    posters: PosterOrigins,
    arrived: Boolean,
) {
    when (val content = state.content) {
        is PersonContent.Failed -> Unit
        PersonContent.Loading ->
            items(SKELETONS, key = { "skeleton$it" }, contentType = { "skeleton" }) {
                Spacer(
                    Modifier.padding(bottom = RowGap)
                        .fillMaxWidth()
                        .aspectRatio(ART_ASPECT)
                        .background(VelvetTheme.colors.surface, VelvetShapes.sm)
                )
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
                    origin = rememberPosterOrigin(title, posters),
                )
            }
        }
    }
}
