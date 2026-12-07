package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.focus.ProvideTitleTint
import codes.afk.velvet.core.designsystem.focus.rememberTitleTint
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.StageTheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.tvWidth
import codes.afk.velvet.core.ui.BackdropBaker
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.core.ui.TvRowsState
import codes.afk.velvet.core.ui.TvTopBar
import codes.afk.velvet.core.ui.rememberTvRowsState
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.HomeTab
import codes.afk.velvet.feature.home.HomeUiState
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.Notices
import codes.afk.velvet.feature.home.ui.SkeletonRow
import kotlinx.collections.immutable.ImmutableList

// `.th-nav`: the top bar stands 22 dp down. The catalogs that did not answer are told under it at the right.
private val NavTop = 22.dp
private val NoticesTop = 72.dp

/**
 * Home on TV, the mock's `tv-home`: the stage at the top (the title's picture at the top right fading into the ground,
 * baked with its shades into one picture, [TvBackdrop]), and on it the title's eyebrow, logo, facts and plot with Play,
 * Details and My List; the top bar over it; and the rows under it, the one focus is in standing 310 dp down. Focus
 * starts on Play (or where it was when the viewer last left); Down goes to the rows, Up from the first row to Play, Up
 * from Play to the top bar, and Down from the top bar back to where focus was. While focus is in the rows the hero
 * follows the card focus rests on, showing its words without the buttons. Back first returns to the Home tab, then to
 * the first row, and only then leaves.
 *
 * The stage, the hero and the top bar are drawn dark on every paper (`StageTheme`); the rows stand on the paper. What
 * has focus fills with the colour of the hero's title (`ProvideTitleTint`), taken as its stage is baked. [baker] bakes
 * the stages and lays out the hero's words, off the main thread.
 */
@Composable
internal fun HomeTvScreen(
    state: HomeUiState,
    destinations: ImmutableList<TopDestination>,
    actions: HomeActions,
    onSelect: (TopDestination) -> Unit,
    restoreKey: String?,
    modifier: Modifier = Modifier,
    baker: BackdropBaker = BackdropBaker.Default,
) {
    VelvetTheme(FormFactor.Tv) { HomeTvContent(state, destinations, actions, onSelect, restoreKey, baker, modifier) }
}

@Composable
private fun HomeTvContent(
    state: HomeUiState,
    destinations: ImmutableList<TopDestination>,
    actions: HomeActions,
    onSelect: (TopDestination) -> Unit,
    restoreKey: String?,
    baker: BackdropBaker,
    modifier: Modifier = Modifier,
) {
    val rows = rememberTvRowsState()
    val targets = remember { RowFocusTargets() }
    val loaded = state.content as? HomeContent.Loaded
    InitialFocus(loaded != null && state.hero != null, restoreKey, restoreRow(loaded, restoreKey), rows, targets)
    BackToTop(state.tab != HomeTab.All || rows.isBelowFirstRow) {
        if (state.tab != HomeTab.All) onSelect(TopDestination.Home) else targets.firstRow.requestFocus()
    }
    val colors = VelvetTheme.colors
    val look = remember(colors) { homeStageLook(colors.stage.bg, straight = !colors.isDark) }
    val backdrop = if (loaded != null) state.hero?.backdrop else null
    ProvideTitleTint(rememberTitleTint(backdrop, null)) {
        // The page's paper under the stage and the rows: one colour over the whole screen, the frame's clear.
        Box(modifier.fillMaxSize().background(colors.bg).testTag("screen:home")) {
            if (loaded != null) {
                StageTheme {
                    TvBackdrop(backdrop, look, baker)
                    TvHero(
                        state.hero,
                        actions,
                        targets.play,
                        targets.content,
                        browsing = rows.isBrowsing,
                        baker = baker,
                        modifier = Modifier.onFocusChanged { if (it.hasFocus) rows.rest() },
                    )
                }
            }
            TvStates(state.content, rows, actions, targets, restoreKey)
            TopBar(state.tab.destination, destinations, onSelect, targets, onStage = loaded != null)
        }
    }
}

/** The top bar, on the stage drawn in its colours, and over a page that has none in the page's. */
@Composable
private fun TopBar(
    current: TopDestination,
    destinations: ImmutableList<TopDestination>,
    onSelect: (TopDestination) -> Unit,
    targets: RowFocusTargets,
    onStage: Boolean,
) {
    val bar =
        @Composable {
            TvTopBar(
                brand = stringResource(R.string.home_brand),
                destinations = destinations,
                current = current,
                onSelect = onSelect,
                navRequester = targets.nav,
                contentRequester = targets.play,
                modifier = Modifier.padding(top = NavTop),
                onPicture = onStage,
            )
        }
    if (onStage) StageTheme(bar) else bar()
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
            TvHomeRows(content, rows, actions, targets, restoreKey)
            TvNotices(content.notices, Modifier.align(Alignment.TopEnd))
        }
        HomeContent.Loading -> LoadingRows()
        HomeContent.NoAddons -> NoAddons(actions)
        is HomeContent.NoCatalogs -> NoCatalogs(content, actions)
        is HomeContent.Empty -> EmptyHome(content)
        HomeContent.Offline -> Offline(actions)
    }
}

/** The catalogs that did not answer, top right under the bar, where they are seen without scrolling. */
@Composable
private fun TvNotices(lines: ImmutableList<String>, modifier: Modifier = Modifier) {
    if (lines.isEmpty()) return
    val surface = VelvetTheme.colors.surface2
    Notices(
        lines,
        modifier
            .padding(top = NoticesTop, end = VelvetSpacing.tvEdge)
            .drawBehind { drawRoundRect(surface, cornerRadius = CornerRadius(VelvetRadius.md.toPx())) }
            .padding(VelvetSpacing.s3)
            .testTag("home:notices"),
    )
}
