package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.frost.rememberStripShown
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.motion.arrival
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.CardMenuSheet
import codes.afk.velvet.core.ui.tabBarClearance
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.HomeUiState
import codes.afk.velvet.feature.home.ui.Notices
import kotlinx.coroutines.delay

private const val HERO_KEY = "hero"

/**
 * Home on the phone, the mock's `home-phone.html`: the hero pager full bleed from the top of the screen, standing on
 * its stage (the room and the art), with the Velvet mark and Settings over it; then Continue Watching and the catalog
 * rows, each a row that scrolls sideways, in one list that scrolls down under the app's floating tab bar. Rows and
 * cards have stable keys and content types, so scrolling reuses what it can. A long press on a card raises its menu as
 * the sheet ([CardMenuSheet]).
 */
@Composable
internal fun HomePhoneScreen(state: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    val arrived = rememberArrivedAfter(state.content is HomeContent.Loading)
    CardMenuSheet(state.menu, actions::onMenuAction, actions::onDismissMenu)
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:home")) {
            // The still blocks stay under what took their place until it has faded in over them.
            if (state.content is HomeContent.Loading || rememberStillFading(arrived)) PhoneLoading(actions)
            when (val content = state.content) {
                is HomeContent.Loaded -> PhoneLoaded(state, content, actions, Modifier.arrival(arrived))
                HomeContent.Loading -> Unit
                else -> PhoneMessage(content, actions, Modifier.arrival(arrived))
            }
        }
    }
}

/** True from when [arrived] turns true until what arrived has faded in over `Arrives`. */
@Composable
private fun rememberStillFading(arrived: Boolean): Boolean {
    var fading by remember { mutableStateOf(false) }
    LaunchedEffect(arrived) {
        if (!arrived) return@LaunchedEffect
        fading = true
        delay(Arrives.MS.toLong())
        fading = false
    }
    return fading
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
    // Each hero's art, which flies to the title page its page opens.
    val origins = remember { HeroOrigins() }
    val end = tabBarClearance()
    Box(modifier.fillMaxSize().backdropSource(page)) {
        HeroStage(state.heroes, pager, tops, origins, Modifier.followHero(list, HERO_KEY).backdropSource(stage))
        LazyColumn(Modifier.fillMaxSize().testTag("home:list"), list, PaddingValues(bottom = end)) {
            item(key = HERO_KEY, contentType = HERO_KEY) {
                PhoneHero(state.heroes, pager, actions, stage, tops, origins, offline = content.isOffline)
            }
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
