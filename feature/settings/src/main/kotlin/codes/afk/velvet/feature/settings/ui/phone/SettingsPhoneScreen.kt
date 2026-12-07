package codes.afk.velvet.feature.settings.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.GroupHead
import codes.afk.velvet.core.designsystem.phone.PageTopBar
import codes.afk.velvet.core.designsystem.phone.TitleUnderTopBar
import codes.afk.velvet.core.designsystem.theme.FormFactor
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
import codes.afk.velvet.feature.settings.ui.ProblemNote
import codes.afk.velvet.feature.settings.ui.SettingsRow
import codes.afk.velvet.feature.settings.ui.SettingsTexts
import codes.afk.velvet.feature.settings.ui.content
import codes.afk.velvet.feature.settings.ui.contentType
import codes.afk.velvet.feature.settings.ui.rememberSettingsTexts
import kotlinx.coroutines.delay

/** The line at the foot: 26 dp under the last group. */
private val FootTop = 26.dp
private val EndSpace = 24.dp
private const val PROBLEM_MILLIS = 4_000L

/**
 * Settings on the phone: Back over the page; the large title; then the groups (add-ons, playback, subtitles,
 * appearance, about) as Hanji's settings rows under their labels, and a line at the foot. It is one lazy list, so only
 * the rows on screen are built. It opens from Home's top row over Home, with no tab bar. An add-on's row opens its page
 * (holding it offers its order and removal); Appearance opens its page; a value raises its choices as the app's one
 * sheet, or as a dialog where there is no sheet; a switch flips.
 */
@Composable
internal fun SettingsPhoneScreen(
    state: SettingsUiState,
    actions: SettingsActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Phone) {
        val colors = VelvetTheme.colors
        var choice by remember { mutableStateOf<Choice?>(null) }
        val texts = rememberSettingsTexts()
        val list = rememberLazyListState()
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
        Box(modifier.fillMaxSize().drawBehind { drawRect(colors.bg) }.testTag("screen:settings")) {
            SettingsPage(state, actions, texts, list, raise, open)
            PageTopBar(
                stringResource(R.string.settings_back),
                onBack,
                Modifier.testTag("settings:top"),
                scrolled = { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 },
            )
            Problem(state.problem, actions, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            choice?.let { shown ->
                ChoiceDialog(shown.content(state, actions, texts) { choice = null }, tv = false) { choice = null }
            }
        }
    }
}

/** The title, the groups and the line at the foot, in one lazy list. */
@Composable
private fun SettingsPage(
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    list: LazyListState,
    onMenu: (Choice) -> Unit,
    open: (Choice) -> Unit,
) {
    val still = remember(state) { state.withoutAddons() }
    val groups =
        PhoneGroup.entries.map { group ->
            val shown = if (group == PhoneGroup.Addons) state else still
            remember(shown, actions, texts, open) { phoneRowsOf(group, shown, actions, texts, open) }
        }
    val resources = LocalResources.current
    val labels = remember(resources) { PhoneGroup.entries.map { resources.getString(it.title).uppercase() } }
    LazyColumn(Modifier.fillMaxSize().testTag("settings:list"), state = list) {
        item(key = "title", contentType = "title") { Title() }
        PhoneGroup.entries.forEachIndexed { index, group ->
            group(group, labels[index], groups[index], part = index + 1, onMenu)
        }
        item(key = "foot", contentType = "foot") { Foot(Modifier.pagePart(PhoneGroup.entries.size + 1)) }
    }
}

/** One group: its label (and the hairline its first row stands under), then its rows, all part [part] of the page. */
private fun LazyListScope.group(
    group: PhoneGroup,
    label: String,
    rows: List<SettingsRow>,
    part: Int,
    onMenu: (Choice) -> Unit,
) {
    if (rows.isEmpty()) return
    item(key = "head:${group.name}", contentType = "head") {
        GroupHead(label, Modifier.padding(horizontal = VelvetSpacing.gutter).pagePart(part))
    }
    items(rows, key = { it.key }, contentType = { it.contentType }) { row ->
        PhoneRow(row, onMenu, Modifier.padding(horizontal = VelvetSpacing.gutter).pagePart(part))
    }
}

@Composable
private fun Title() {
    val display = VelvetTheme.type.display
    val ink = VelvetTheme.colors.fg
    BasicText(
        stringResource(R.string.settings_title),
        Modifier.windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = VelvetSpacing.gutter, top = TitleUnderTopBar)
            .pagePart(0, wordsOnly = true)
            .cssLineBox(display),
        style = display,
        color = { ink },
    )
}

@Composable
private fun Foot(modifier: Modifier = Modifier) {
    val type = VelvetTheme.type
    val ink = VelvetTheme.colors.fgDim
    val centred = remember(type) { type.sub.copy(textAlign = TextAlign.Center) }
    BasicText(
        stringResource(R.string.settings_foot),
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = VelvetSpacing.gutter, end = VelvetSpacing.gutter, top = FootTop, bottom = EndSpace),
        style = centred,
        color = { ink },
    )
}

/** A line at the bottom when something could not be saved; it goes by itself after a few seconds. */
@Composable
private fun Problem(problem: SettingsProblem?, actions: SettingsActions, modifier: Modifier = Modifier) {
    if (problem == null) return
    LaunchedEffect(problem) {
        delay(PROBLEM_MILLIS)
        actions.onProblemShown()
    }
    ProblemNote(
        stringResource(
            if (problem == SettingsProblem.CouldNotSave) R.string.settings_problem_save
            else R.string.settings_problem_addons
        ),
        modifier.padding(VelvetSpacing.s4).testTag("settings:problem"),
    )
}
