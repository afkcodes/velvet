package codes.afk.velvet.feature.settings.addon.ui.phone

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.StripUnderTopBar
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.frost.rememberStripShown
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.PageGlow
import codes.afk.velvet.core.designsystem.phone.PageTopBar
import codes.afk.velvet.core.designsystem.phone.followPage
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.addon.AddonPage
import codes.afk.velvet.feature.settings.addon.AddonPageActions
import codes.afk.velvet.feature.settings.addon.AddonPageContent
import codes.afk.velvet.feature.settings.addon.AddonPageUiState
import kotlinx.coroutines.delay

private val EndSpace = 24.dp
private const val PROBLEM_MILLIS = 4_000L

/**
 * An add-on's own page on the phone, the mock's `m-addon.html`: Back over the page; the add-on's tile, name and how it
 * is answering; what it provides as tags of frost and what it says of itself; then this add-on (on or off, its link,
 * only ever masked, and Check it now), how it answered over the last seven days, and Remove, which asks for a second
 * tap. Once the add-on is gone (removed here or elsewhere) the page goes back by itself.
 */
@Composable
internal fun AddonPagePhoneScreen(state: AddonPageUiState, actions: AddonPageActions, modifier: Modifier = Modifier) {
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        val scroll = rememberScrollState()
        val page = rememberBackdrop()
        val stage = rememberBackdrop()
        GoneGoesBack(state.content == AddonPageContent.Gone, actions)
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:addon")) {
            Box(Modifier.fillMaxSize().backdropSource(page)) {
                PageGlow(Modifier.followPage { scroll.value }.backdropSource(stage))
                (state.content as? AddonPageContent.Loaded)?.let { AddonContent(it.page, actions, stage, scroll) }
            }
            StatusBarStrip(page, shown = rememberStripShown { scroll.value }, below = StripUnderTopBar)
            PageTopBar(stringResource(R.string.settings_back), actions::onBack, page, Modifier.testTag("addon:top"))
            Problem(state, actions, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

@Composable
private fun AddonContent(page: AddonPage, actions: AddonPageActions, stage: Backdrop, scroll: ScrollState) {
    Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("addon:list")) {
        AddonHead(page, Modifier.pagePart(0))
        AddonOffers(page, stage, Modifier.pagePart(1))
        ThisAddon(page, actions, Modifier.pagePart(2))
        LastSevenDays(page, Modifier.pagePart(PART_DAYS))
        RemoveAddon(page, actions, Modifier.pagePart(PART_REMOVE))
        Spacer(Modifier.navigationBarsPadding().height(EndSpace))
    }
}

private const val PART_DAYS = 3
private const val PART_REMOVE = 4

/** The add-on is no longer installed: the page has nothing to show, so it goes back, once. */
@Composable
private fun GoneGoesBack(gone: Boolean, actions: AddonPageActions) {
    val current = rememberUpdatedState(actions)
    LaunchedEffect(gone) { if (gone) current.value.onBack() }
}

/** A line at the bottom when a choice could not be saved; it goes by itself after a few seconds. */
@Composable
private fun Problem(state: AddonPageUiState, actions: AddonPageActions, modifier: Modifier = Modifier) {
    if (state.problem == null) return
    LaunchedEffect(state.problem) {
        delay(PROBLEM_MILLIS)
        actions.onProblemShown()
    }
    BasicText(
        stringResource(R.string.settings_problem_save),
        modifier
            .padding(VelvetSpacing.lg)
            .background(VelvetColors.card, VelvetShapes.group)
            .padding(VelvetSpacing.lg)
            .testTag("addon:problem"),
        style = VelvetTheme.typography.body.copy(color = VelvetColors.fg),
    )
}
