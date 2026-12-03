package codes.afk.velvet.feature.settings.ui.phone

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.SettingsProblem
import codes.afk.velvet.feature.settings.SettingsUiState
import codes.afk.velvet.feature.settings.cast.ui.phone.rememberShowCastKey
import codes.afk.velvet.feature.settings.ui.Choice
import codes.afk.velvet.feature.settings.ui.ChoiceDialog
import codes.afk.velvet.feature.settings.ui.content
import codes.afk.velvet.feature.settings.ui.rememberSettingsTexts
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

/** `.ptl.below`: under the top row, the title 58 dp under the status bar (the mock's 92 under its 34 dp bar). */
private val HeadingTop = 58.dp
internal val Gutter = 16.dp

/** `.foot`: 26 dp under the last group. */
private val FootTop = 26.dp
private val EndSpace = 24.dp
private const val PROBLEM_MILLIS = 4_000L

/**
 * Settings on the phone, the mock's `settings.html`: Back, a circle of frost, over the page; the title; then the groups
 * on their quiet cards (add-ons, playback, subtitles, about), every row with its glyph, and a line at the foot. It
 * opens from Home's top row over Home, with no tab bar. An add-on's row opens its page (holding it offers its order and
 * removal); a value raises its choices as the app's one sheet (`m-quality.html`), or as a dialog where there is no
 * sheet; a switch flips.
 */
@Composable
internal fun SettingsPhoneScreen(
    state: SettingsUiState,
    actions: SettingsActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        var choice by remember { mutableStateOf<Choice?>(null) }
        val texts = rememberSettingsTexts()
        val scroll = rememberScrollState()
        val page = rememberBackdrop()
        val showChoice = rememberShowChoice { it.content(state, actions, texts) {} }
        val showCastKey = rememberShowCastKey({ state.castKey }, actions)
        // A choice raises the sheet, or its dialog where there is no sheet; the TMDB token has a sheet of its own.
        val raise =
            remember(showChoice, showCastKey) {
                { next: Choice ->
                    val show = if (next == Choice.CastKey) showCastKey else showChoice?.let { { it(next) } }
                    show?.invoke() ?: run { choice = next }
                }
            }
        // An add-on's row opens its page where the app has one; anything else its choice.
        val open =
            remember(actions, raise) {
                { next: Choice ->
                    val addonPage = actions.onOpenAddon
                    if (next is Choice.Addon && addonPage != null) addonPage(next.key) else raise(next)
                }
            }
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:settings")) {
            Box(Modifier.fillMaxSize().backdropSource(page)) {
                PageGlow(Modifier.followPage { scroll.value })
                SettingsPage(state, actions, scroll, raise, open)
            }
            StatusBarStrip(page, shown = rememberStripShown { scroll.value }, below = StripUnderTopBar)
            PageTopBar(stringResource(R.string.settings_back), onBack, page, Modifier.testTag("settings:top"))
            Problem(state.problem, actions, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            choice?.let { shown ->
                ChoiceDialog(shown.content(state, actions, texts) { choice = null }, tv = false) { choice = null }
            }
        }
    }
}

/** The title, the groups and the line at the foot, which scroll. */
@Composable
private fun SettingsPage(
    state: SettingsUiState,
    actions: SettingsActions,
    scroll: ScrollState,
    onMenu: (Choice) -> Unit,
    open: (Choice) -> Unit,
) {
    val texts = rememberSettingsTexts()
    Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("settings:list")) {
        BasicText(
            stringResource(R.string.settings_title),
            Modifier.windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = Gutter, top = HeadingTop)
                .pagePart(0, wordsOnly = true)
                .cssLineBox(VelvetTheme.typography.pageHeading),
            style = VelvetTheme.typography.pageHeading,
        )
        val still = remember(state) { state.withoutAddons() }
        val groups =
            PhoneGroup.entries.map { group ->
                val shown = if (group == PhoneGroup.Addons) state else still
                remember(shown, actions, texts, open) { phoneRowsOf(group, shown, actions, texts, open) }
            }
        var left = rememberRowsBuilt(groups.sumOf { it.size }, atOnce = { scroll.value > 0 })
        PhoneGroup.entries.forEachIndexed { index, group ->
            val rows = groups[index].take(left).toImmutableList()
            left -= rows.size
            if (rows.isNotEmpty()) {
                SettingsGroup(stringResource(group.title).uppercase(), rows, onMenu, Modifier.pagePart(index + 1))
            }
        }
        BasicText(
            stringResource(R.string.settings_foot),
            Modifier.fillMaxWidth()
                .padding(start = Gutter, end = Gutter, top = FootTop)
                .pagePart(PhoneGroup.entries.size + 1, wordsOnly = true),
            style = VelvetTheme.typography.note.copy(textAlign = TextAlign.Center),
        )
        Spacer(Modifier.navigationBarsPadding().height(EndSpace))
    }
}

/** A line at the bottom when something could not be saved; it goes by itself after a few seconds. */
@Composable
private fun Problem(problem: SettingsProblem?, actions: SettingsActions, modifier: Modifier = Modifier) {
    if (problem == null) return
    LaunchedEffect(problem) {
        delay(PROBLEM_MILLIS)
        actions.onProblemShown()
    }
    BasicText(
        stringResource(
            if (problem == SettingsProblem.CouldNotSave) R.string.settings_problem_save
            else R.string.settings_problem_addons
        ),
        modifier
            .padding(Gutter)
            .background(VelvetColors.card, VelvetShapes.group)
            .padding(VelvetSpacing.lg)
            .testTag("settings:problem"),
        style = VelvetTheme.typography.body.copy(color = VelvetColors.fg),
    )
}
