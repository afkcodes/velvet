package codes.afk.velvet.feature.library.ui.phone

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.PageTitle
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.phone.PhonePill
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rememberPillFill
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.PageMessage
import codes.afk.velvet.core.ui.PhoneGridPoster
import codes.afk.velvet.core.ui.PosterSkeleton
import codes.afk.velvet.core.ui.tabBarClearance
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

private val Gutter = VelvetSpacing.xl
private const val COLUMNS = 3

/** The space under each poster row, caption included: the mockup's 18 dp row gap. */
private val RowGap = 18.dp

// The labels are 16 dp text 20 dp under the pills; their tap target is 44 dp tall around them: 6 dp above, none below.
private val ControlHeight = 44.dp
private val ControlsTop = 6.dp
private const val SKELETONS = 9

/**
 * The Library on the phone: the page title, the three lists as pills with their counts, the filter and the order, then
 * the posters in three columns, each with its tag, its progress or its tick. The tab bar is the app's, floating over
 * the grid's end. The grid scrolls under the status bar, so the shade sits over it.
 */
@Composable
internal fun LibraryPhoneScreen(state: LibraryUiState, actions: LibraryActions, modifier: Modifier = Modifier) {
    val arrived = rememberArrivedAfter(state.content == LibraryContent.Loading)
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        val backdrop = rememberBackdrop()
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:library")) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUMNS),
                modifier = Modifier.fillMaxSize().backdropSource(backdrop).testTag("library:grid"),
                // The end scrolls clear of the app's floating tab bar.
                contentPadding = PaddingValues(start = Gutter, end = Gutter, bottom = tabBarClearance()),
                horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
            ) {
                header(state, actions)
                body(state, actions, if (arrived) Arrives.fade() else null)
                item(key = "end", span = { GridItemSpan(COLUMNS) }) { Spacer(Modifier.padding(VelvetSpacing.sm)) }
            }
            StatusBarStrip(backdrop)
        }
    }
}

private fun LazyGridScope.header(state: LibraryUiState, actions: LibraryActions) {
    item(key = "title", span = { GridItemSpan(COLUMNS) }) {
        PageTitle(
            stringResource(R.string.library_title),
            Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = 14.dp),
        )
    }
    item(key = "lists", span = { GridItemSpan(COLUMNS) }) { Lists(state, actions) }
    item(key = "controls", span = { GridItemSpan(COLUMNS) }) { Controls(state, actions) }
}

@Composable
private fun Lists(state: LibraryUiState, actions: LibraryActions) {
    val fill = rememberPillFill()
    Row(Modifier.padding(top = VelvetSpacing.lg), horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.sm)) {
        LibraryList.entries.forEach { list ->
            PhonePill(
                text = list.label(),
                selected = state.list == list,
                onClick = { actions.onSelectList(list) },
                modifier = Modifier.testTag("library:${list.name}"),
                count = state.counts.of(list).toString(),
                fill = fill,
            )
        }
    }
}

/** "Movies and series" and "Recently added": tapping either goes to the next choice. */
@Composable
private fun Controls(state: LibraryUiState, actions: LibraryActions) {
    Row(
        Modifier.fillMaxWidth().padding(top = ControlsTop),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ControlLabel(state.filter.label(), null, actions::onNextFilter, "library:filter")
        ControlLabel(state.sort.label(state.list), RemixIcon.Sort, actions::onNextSort, "library:sort")
    }
}

@Composable
private fun ControlLabel(text: String, icon: RemixIcon?, onClick: () -> Unit, tag: String) {
    Row(
        Modifier.pressable(onClick).testTag(tag).heightIn(min = ControlHeight),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) VelvetIcon(icon, null, Modifier.size(16.dp), tint = VelvetColors.fg2)
        BasicText(text, style = VelvetTheme.typography.facts)
    }
}

private fun LazyGridScope.body(state: LibraryUiState, actions: LibraryActions, fadeIn: FiniteAnimationSpec<Float>?) {
    when (val content = state.content) {
        LibraryContent.Loading ->
            items(SKELETONS, key = { "skeleton$it" }) {
                PosterSkeleton(Modifier.padding(bottom = RowGap))
            }
        is LibraryContent.Empty ->
            item(key = "empty", span = { GridItemSpan(COLUMNS) }) {
                PageMessage(
                    content.title(),
                    content.body(),
                    Modifier.padding(top = VelvetSpacing.xxl).testTag("library:empty"),
                )
            }
        is LibraryContent.Loaded ->
            items(content.posters, key = { it.key }, contentType = { "poster" }) { poster ->
                Poster(poster, state.list, actions, Modifier.animateItem(fadeIn, null, null))
            }
    }
}

@Composable
private fun Poster(poster: LibraryPoster, list: LibraryList, actions: LibraryActions, modifier: Modifier = Modifier) {
    PhoneGridPoster(
        poster = poster.poster,
        name = poster.name,
        caption = poster.name,
        onClick = { actions.onOpen(poster) },
        modifier = modifier.padding(bottom = RowGap).testTag("library:poster:${poster.id}"),
        onLongClick = if (list == LibraryList.Watchlist) ({ actions.onRemoveFromWatchlist(poster) }) else null,
    ) {
        PosterTagsOverlay(poster.tags)
    }
}
