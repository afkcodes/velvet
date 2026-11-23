package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.motion.arrival
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.phone.PhoneButton
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.tabBarClearance
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.HomeUiState
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.EmptyMessage
import codes.afk.velvet.feature.home.ui.Notices
import codes.afk.velvet.feature.home.ui.SkeletonRow

private const val HERO_KEY = "hero"

/** Once the page has moved this far, the status bar's strip fades in (`scrollTop > 40` in the mock), over 250 ms. */
private val StripAfter = 40.dp
private const val STRIP_FADE_MILLIS = 250

/**
 * Home on the phone, the mock's `home-phone.html`: the hero pager full bleed from the top of the screen, standing on
 * its stage (the room and the art), with the Velvet mark and Settings over it; then Continue Watching and the catalog
 * rows, each a row that scrolls sideways, in one list that scrolls down under the app's floating tab bar. Rows and
 * cards have stable keys and content types, so scrolling reuses what it can.
 */
@Composable
internal fun HomePhoneScreen(state: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    val arrived = rememberArrivedAfter(state.content is HomeContent.Loading)
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:home")) {
            when (val content = state.content) {
                is HomeContent.Loaded -> PhoneLoaded(state, content, actions, Modifier.arrival(arrived))
                HomeContent.Loading -> PhoneLoading()
                HomeContent.NoAddons -> PhoneMessage(actions, content)
                is HomeContent.Empty -> PhoneMessage(actions, content)
                HomeContent.Offline -> PhoneMessage(actions, content)
            }
        }
    }
}

@Composable
private fun PhoneLoaded(
    state: HomeUiState,
    content: HomeContent.Loaded,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val pager = rememberPagerState { state.heroes.size }
    // The page, which the status bar's strip blurs; and the stage, which the hero's glass blurs.
    val page = rememberBackdrop()
    val stage = rememberBackdrop()
    // Where each hero's words begin, which anchors the blur under them.
    val tops = remember { HeroWordTops() }
    val end = tabBarClearance()
    Box(modifier.fillMaxSize().backdropSource(page)) {
        HeroStage(state.heroes, pager, tops, Modifier.followHero(list, HERO_KEY).backdropSource(stage))
        LazyColumn(Modifier.fillMaxSize().testTag("home:list"), list, PaddingValues(bottom = end)) {
            item(key = HERO_KEY, contentType = HERO_KEY) { PhoneHero(state.heroes, pager, actions, stage, tops) }
            items(content.items, key = { it.key }, contentType = { it.contentType() }) {
                PhoneSection(
                    it,
                    actions,
                    Modifier.animateItem(Arrives.fade(), placementSpec = null, fadeOutSpec = null),
                )
            }
            if (content.notices.isNotEmpty()) {
                item(key = "notices", contentType = "notices") {
                    Notices(content.notices, Modifier.padding(top = SectionTop).padding(horizontal = VelvetSpacing.lg))
                }
            }
        }
    }
    StatusBarStrip(page, shown = rememberStripShown(list))
}

/** How much of the status bar's strip shows: none at the top, all once the page has moved, faded between. */
@Composable
private fun rememberStripShown(list: LazyListState): () -> Float {
    val after = with(LocalDensity.current) { StripAfter.roundToPx() }
    val moved =
        remember(list, after) {
            derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > after }
        }
    val shown = animateFloatAsState(if (moved.value) 1f else 0f, tween(STRIP_FADE_MILLIS), label = "statusStrip")
    return remember(shown) { { shown.value } }
}

/** Placeholders for the hero and two rows until the first rows arrive. */
@Composable
private fun PhoneLoading() {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(HeroItemHeight).background(VelvetColors.card))
        Column(
            Modifier.padding(top = SectionTop),
            verticalArrangement = Arrangement.spacedBy(SectionTop),
        ) {
            SkeletonRow(CardKind.Wide, CardKind.Wide.phoneWidth, VelvetSpacing.lg)
            SkeletonRow(CardKind.Poster, CardKind.Poster.phoneWidth, VelvetSpacing.lg)
        }
    }
}

/** No add-ons, or add-ons that gave nothing: say so, and what to do. */
@Composable
private fun PhoneMessage(actions: HomeActions, content: HomeContent) {
    Box(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = VelvetSpacing.xl),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (content is HomeContent.Empty) {
            EmptyMessage(stringResource(R.string.home_empty_title), stringResource(R.string.home_empty_body)) {
                Notices(content.notices)
            }
        } else if (content is HomeContent.Offline) {
            EmptyMessage(stringResource(R.string.home_offline_title), stringResource(R.string.home_offline_body)) {
                PhoneButton(
                    text = stringResource(R.string.home_retry),
                    onClick = actions::onRetry,
                    modifier = Modifier.fillMaxWidth().testTag("home:retry"),
                    style = ButtonStyle.Primary,
                )
            }
        } else {
            EmptyMessage(stringResource(R.string.home_no_addons_title), stringResource(R.string.home_no_addons_body)) {
                PhoneButton(
                    text = stringResource(R.string.home_add_addon),
                    onClick = actions::onAddAddon,
                    modifier = Modifier.fillMaxWidth().testTag("home:add"),
                    style = ButtonStyle.Primary,
                )
            }
        }
    }
}
