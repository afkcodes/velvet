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
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.phone.PhonePillButton
import codes.afk.velvet.core.designsystem.phone.phoneWidth
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.animateTitleTint
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.HomeContent
import codes.afk.velvet.feature.home.HomeUiState
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.EmptyMessage
import codes.afk.velvet.feature.home.ui.Notices
import codes.afk.velvet.feature.home.ui.SkeletonRow

/** The hero is this share of the screen's height (580 of 915 dp in the prototype), and never taller than this. */
private const val HERO_SHARE = 0.63f
private val HeroMax = 640.dp
private val SectionGap = VelvetSpacing.xl

/**
 * Home on the phone: the hero under the status bar, then continue watching and the catalog rows, each a row that
 * scrolls sideways, in one list that scrolls down. The bottom navigation is the app's and sits below this screen, so
 * the list needs no inset at the bottom; the top is the hero's own picture, full-bleed. Rows and cards have stable keys
 * and content types, so scrolling reuses what it can.
 */
@Composable
internal fun HomePhoneScreen(state: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    VelvetTheme(FormFactor.Phone, animateTitleTint(state.tint), VelvetTheme.focusStyle) {
        Box(modifier.fillMaxSize().background(VelvetColors.ground).testTag("screen:home")) {
            when (val content = state.content) {
                is HomeContent.Loaded -> PhoneLoaded(state, content, actions)
                HomeContent.Loading -> PhoneLoading()
                HomeContent.NoAddons -> PhoneMessage(actions, content)
                is HomeContent.Empty -> PhoneMessage(actions, content)
            }
        }
    }
}

@Composable
private fun PhoneLoaded(state: HomeUiState, content: HomeContent.Loaded, actions: HomeActions) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heroHeight = (maxHeight * HERO_SHARE).coerceAtMost(HeroMax)
        LazyColumn(
            Modifier.fillMaxSize().testTag("home:list"),
            verticalArrangement = Arrangement.spacedBy(SectionGap),
        ) {
            item(key = "hero", contentType = "hero") { PhoneHero(state.hero, actions, maxWidth, heroHeight) }
            if (content.notices.isNotEmpty()) {
                item(key = "notices", contentType = "notices") {
                    Notices(content.notices, Modifier.padding(horizontal = VelvetSpacing.xl))
                }
            }
            items(content.items, key = { it.key }, contentType = { it.contentType() }) { item ->
                PhoneSection(item, actions)
            }
            item(key = "end", contentType = "end") { Box(Modifier.height(VelvetSpacing.lg)) }
        }
    }
}

/** Placeholders for the hero and two rows until the first rows arrive. */
@Composable
private fun PhoneLoading() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height((maxHeight * HERO_SHARE).coerceAtMost(HeroMax)).background(VelvetColors.s1))
        Box(
            Modifier.fillMaxSize().padding(top = (maxHeight * HERO_SHARE).coerceAtMost(HeroMax) + SectionGap),
            contentAlignment = Alignment.TopStart,
        ) {
            Skeletons(CardKind.Wide.phoneWidth)
        }
    }
}

@Composable
private fun Skeletons(width: Dp) {
    Column(verticalArrangement = Arrangement.spacedBy(SectionGap)) {
        SkeletonRow(CardKind.Wide, width, VelvetSpacing.xl)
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
                PhonePillButton(
                    text = stringResource(R.string.home_add_addon),
                    onClick = actions::onAddAddon,
                    modifier = Modifier.fillMaxWidth().testTag("home:add"),
                    style = ButtonStyle.Primary,
                )
            }
        }
    }
}
