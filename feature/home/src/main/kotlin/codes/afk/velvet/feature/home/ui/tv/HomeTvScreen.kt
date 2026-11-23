package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.core.designsystem.tv.tvWidth
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.core.ui.TvRowsState
import codes.afk.velvet.core.ui.TvTopBar
import codes.afk.velvet.core.ui.rememberTvRowsState
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.HomeTab
import codes.afk.velvet.feature.home.HomeUiState
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.EmptyMessage
import codes.afk.velvet.feature.home.ui.Notices
import codes.afk.velvet.feature.home.ui.SkeletonRow
import kotlinx.collections.immutable.ImmutableList

/** Where the peeking row starts: its heading is 398 dp down a 540 dp screen, so the cards show about 100 dp of 124. */
private val RowsTop = 398.dp
private val NavTop = 19.dp
private val NoticesTop = 72.dp

/**
 * Home on TV: the art of the title in focus fills the screen under a left and a bottom shade, its text and the white
 * Play button at the left, the top bar, and a row of 16:9 cards peeking at the bottom. Focus starts on Play (or where
 * it was when the user last left); Down goes to the row, Up from the row to Play, Up from Play to the top bar, and Down
 * from the top bar back to Play. Back first returns to the Home tab, then to the first row, and only then leaves.
 */
@Composable
internal fun HomeTvScreen(
    state: HomeUiState,
    destinations: ImmutableList<TopDestination>,
    actions: HomeActions,
    onSelect: (TopDestination) -> Unit,
    restoreKey: String?,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Tv, VelvetTheme.focusStyle) {
        HomeTvContent(state, destinations, actions, onSelect, restoreKey, modifier)
    }
}

@Composable
private fun HomeTvContent(
    state: HomeUiState,
    destinations: ImmutableList<TopDestination>,
    actions: HomeActions,
    onSelect: (TopDestination) -> Unit,
    restoreKey: String?,
    modifier: Modifier = Modifier,
) {
    val rows = rememberTvRowsState()
    val targets = remember { RowFocusTargets() }
    val loaded = state.content as? HomeContent.Loaded
    InitialFocus(loaded != null && state.hero != null, restoreKey, restoreRow(loaded, restoreKey), rows, targets)
    BackToTop(state.tab != HomeTab.All || rows.isBelowFirstRow) {
        if (state.tab != HomeTab.All) onSelect(TopDestination.Home) else targets.firstRow.requestFocus()
    }
    Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:home")) {
        TvBackdrop(if (loaded != null) state.hero?.backdrop else null)
        if (loaded != null) TvHero(state.hero, actions, targets.play, targets.content)
        TvStates(state.content, rows, actions, targets, restoreKey)
        TvTopBar(
            brand = stringResource(R.string.home_brand),
            destinations = destinations,
            current = state.tab.destination,
            onSelect = onSelect,
            navRequester = targets.nav,
            contentRequester = targets.play,
            modifier = Modifier.padding(top = NavTop),
        )
    }
}

/** Focus is on the top bar until the hero arrives, then moves to where it was, or to Play. */
@Composable
private fun InitialFocus(
    ready: Boolean,
    restoreKey: String?,
    restoreRow: Int,
    rows: TvRowsState,
    targets: RowFocusTargets,
) {
    LaunchedEffect(Unit) { targets.nav.requestFocus() }
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        // The hero and rows are composed while the screen is laid out: one frame later they have something to take
        // focus.
        withFrameNanos {}
        if (restoreRow > 0) {
            rows.scrollToRow(restoreRow)
            withFrameNanos {}
        }
        val restored = restoreKey != null && targets.restore.requestFocus()
        if (!restored) targets.play.requestFocus()
    }
}

/**
 * The row that holds the card focus was on ("row key/title id"), so it can be brought into view first; 0 if unknown.
 */
private fun restoreRow(content: HomeContent.Loaded?, restoreKey: String?): Int {
    if (content == null || restoreKey == null) return 0
    return content.items.indexOfFirst { restoreKey.startsWith(it.key + "/") }.coerceAtLeast(0)
}

/** Back goes to the Home tab or to the first row before it leaves; with nothing to undo it is the app's. */
@Composable
private fun BackToTop(enabled: Boolean, onBack: () -> Unit) {
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = enabled,
        onBackCompleted = onBack,
    )
}

@Composable
private fun LoadingRows() {
    Box(Modifier.fillMaxSize().padding(top = RowsTop)) {
        SkeletonRow(CardKind.Wide, CardKind.Wide.tvWidth, VelvetSpacing.tvEdge)
    }
}

/** What fills the screen under the hero and the bar: the rows, or the message for the state Home is in. */
@Composable
private fun BoxScope.TvStates(
    content: HomeContent,
    rows: TvRowsState,
    actions: HomeActions,
    targets: RowFocusTargets,
    restoreKey: String?,
) {
    when (content) {
        is HomeContent.Loaded -> {
            TvHomeRows(content, rows, actions, targets, restoreKey, RowsTop)
            TvNotices(content.notices, Modifier.align(Alignment.TopEnd))
        }
        HomeContent.Loading -> LoadingRows()
        HomeContent.NoAddons -> NoAddons(actions)
        is HomeContent.Empty -> EmptyHome(content)
        HomeContent.Offline -> Offline(actions)
    }
}

@Composable
private fun NoAddons(actions: HomeActions) {
    val add = remember { FocusRequester() }
    LaunchedEffect(Unit) { add.requestFocus() }
    Box(Modifier.fillMaxSize().padding(horizontal = VelvetSpacing.tvEdge), contentAlignment = Alignment.CenterStart) {
        EmptyMessage(
            title = stringResource(R.string.home_no_addons_title),
            body = stringResource(R.string.home_no_addons_body),
            modifier = Modifier.widthIn(max = VelvetSpacing.tvReadableWidth),
        ) {
            TvButton(
                text = stringResource(R.string.home_add_addon),
                onClick = actions::onAddAddon,
                modifier = Modifier.focusRequester(add).testTag("home:add"),
                style = ButtonStyle.Primary,
            )
        }
    }
}

@Composable
private fun Offline(actions: HomeActions) {
    val retry = remember { FocusRequester() }
    LaunchedEffect(Unit) { retry.requestFocus() }
    Box(Modifier.fillMaxSize().padding(horizontal = VelvetSpacing.tvEdge), contentAlignment = Alignment.CenterStart) {
        EmptyMessage(
            title = stringResource(R.string.home_offline_title),
            body = stringResource(R.string.home_offline_body),
            modifier = Modifier.widthIn(max = VelvetSpacing.tvReadableWidth),
        ) {
            TvButton(
                text = stringResource(R.string.home_retry),
                onClick = actions::onRetry,
                modifier = Modifier.focusRequester(retry).testTag("home:retry"),
                style = ButtonStyle.Primary,
            )
        }
    }
}

@Composable
private fun EmptyHome(content: HomeContent.Empty) {
    Box(Modifier.fillMaxSize().padding(horizontal = VelvetSpacing.tvEdge), contentAlignment = Alignment.CenterStart) {
        EmptyMessage(
            title = stringResource(R.string.home_empty_title),
            body = stringResource(R.string.home_empty_body),
            modifier = Modifier.widthIn(max = VelvetSpacing.tvReadableWidth),
        ) {
            Notices(content.notices)
        }
    }
}

/** The catalogs that did not answer, top right under the bar, where they are seen without scrolling. */
@Composable
private fun TvNotices(lines: ImmutableList<String>, modifier: Modifier = Modifier) {
    if (lines.isEmpty()) return
    Notices(
        lines,
        modifier
            .padding(top = NoticesTop, end = VelvetSpacing.tvEdge)
            .background(VelvetColors.card, VelvetShapes.group)
            .padding(VelvetSpacing.md)
            .testTag("home:notices"),
    )
}
