package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.component.StatusBarBlur
import codes.afk.velvet.core.designsystem.component.rememberScrollBackdrop
import codes.afk.velvet.core.designsystem.component.scrollBackdrop
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.phone.PhoneButton
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.HomeUiState
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.EmptyMessage
import codes.afk.velvet.feature.home.ui.Notices
import codes.afk.velvet.feature.home.ui.SkeletonRow

/** The hero is the mockup's 610 dp, and never more than this share of a short screen. */
private val HeroHeight = 560.dp
private const val HERO_MAX_SHARE = 0.64f
private val SectionGap = 30.dp

/** The hero's page dots already leave room under it, so the first section follows closer (mockup: 6 dp). */
private val AfterHeroGap = 6.dp

/**
 * Home on the phone (design/marquee/m-home-phone.html): the hero pager under the status bar, then Continue Watching and
 * the catalog rows, each a row that scrolls sideways, in one list that scrolls down. The bottom bar is the app's and
 * sits below this screen, so the list needs no inset at the bottom. Rows and cards have stable keys and content types,
 * so scrolling reuses what it can.
 */
@Composable
internal fun HomePhoneScreen(state: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:home")) {
            when (val content = state.content) {
                is HomeContent.Loaded -> PhoneLoaded(state, content, actions)
                HomeContent.Loading -> PhoneLoading()
                HomeContent.NoAddons -> PhoneMessage(actions, content)
                is HomeContent.Empty -> PhoneMessage(actions, content)
            }
        }
    }
}

private fun Dp.heroHeight(screen: Dp): Dp = minOf(this, screen * HERO_MAX_SHARE)

@Composable
private fun PhoneLoaded(state: HomeUiState, content: HomeContent.Loaded, actions: HomeActions) {
    val backdrop = rememberScrollBackdrop()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heroHeight = HeroHeight.heroHeight(maxHeight)
        // Each section brings its own space above it: the first one sits closer under the hero, whose dots leave room.
        LazyColumn(Modifier.fillMaxSize().scrollBackdrop(backdrop).testTag("home:list")) {
            item(key = "hero", contentType = "hero") { PhoneHero(state.heroes, actions, maxWidth, heroHeight) }
            if (content.notices.isNotEmpty()) {
                item(key = "notices", contentType = "notices") {
                    Notices(
                        content.notices,
                        Modifier.padding(top = AfterHeroGap).padding(horizontal = VelvetSpacing.xl),
                    )
                }
            }
            itemsIndexed(content.items, key = { _, row -> row.key }, contentType = { _, row -> row.contentType() }) {
                index,
                item ->
                val first = index == 0 && content.notices.isEmpty()
                PhoneSection(item, actions, Modifier.padding(top = if (first) AfterHeroGap else SectionGap))
            }
            item(key = "end", contentType = "end") { Box(Modifier.height(VelvetSpacing.lg)) }
        }
        // Rows scroll under the status bar, which blurs them (the hero has its own shade there).
        StatusBarBlur(backdrop)
    }
}

/** Placeholders for the hero and two rows until the first rows arrive. */
@Composable
private fun PhoneLoading() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heroHeight = HeroHeight.heroHeight(maxHeight)
        Box(Modifier.fillMaxWidth().height(heroHeight).background(VelvetColors.card))
        Box(Modifier.fillMaxSize().padding(top = heroHeight + AfterHeroGap), contentAlignment = Alignment.TopStart) {
            SkeletonRows()
        }
    }
}

@Composable
private fun SkeletonRows() {
    Column(verticalArrangement = Arrangement.spacedBy(SectionGap)) {
        SkeletonRow(CardKind.Wide, CardKind.Wide.phoneWidth, VelvetSpacing.xl)
        SkeletonRow(CardKind.Poster, CardKind.Poster.phoneWidth, VelvetSpacing.xl)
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
