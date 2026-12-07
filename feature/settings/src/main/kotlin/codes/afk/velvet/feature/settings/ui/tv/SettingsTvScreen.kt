package codes.afk.velvet.feature.settings.ui.tv

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvSideTab
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.core.ui.TvTopBar
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.SettingsUiState
import codes.afk.velvet.feature.settings.appearance.ui.tv.AppearanceTvPane
import codes.afk.velvet.feature.settings.cast.ui.tv.CastKeyTvDialog
import codes.afk.velvet.feature.settings.ui.Choice
import codes.afk.velvet.feature.settings.ui.ChoiceDialog
import codes.afk.velvet.feature.settings.ui.SettingsGroup
import codes.afk.velvet.feature.settings.ui.content
import codes.afk.velvet.feature.settings.ui.rememberSettingsTexts
import codes.afk.velvet.feature.settings.ui.rowsOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// `tv-appearance`: the top bar 22 dp down; the sections 40 dp in and 96 dp down, 220 wide, 4 apart; the pane 300 dp in
// and 92 dp down, 48 from the right.
private val NavTop = 22.dp
private val SidesTop = 96.dp
private val SidesStart = 40.dp
private val SidesWidth = 220.dp
private val SidesGap = 4.dp
private val PaneTop = 92.dp
private val PaneStart = 300.dp
private val PaneEnd = 48.dp

/**
 * Settings on TV (the mock's `tv-appearance`): the top bar; the sections down the left (Add-ons, Playback, Subtitles,
 * Appearance, About), the one shown chosen; and at the right the pane of the one in focus: Appearance's papers and
 * accents, or the others' rows. Moving down the sections shows each one's pane; Right enters it (Appearance at the
 * chosen paper); Left from the pane comes back to its section. OK changes a value (a choice opens a list), flips a
 * switch or opens a page (Backup, adding an add-on), Back from which brings focus back to that row. Up from the first
 * section goes to the top bar and Down from the top bar returns here.
 */
@Composable
internal fun SettingsTvScreen(
    state: SettingsUiState,
    destinations: ImmutableList<TopDestination>,
    actions: SettingsActions,
    onSelect: (TopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Tv) {
        val colors = VelvetTheme.colors
        // Kept with the screen's saved state, so a page opened from a row comes back to the same pane and row.
        var group by rememberSaveable { mutableStateOf(SettingsGroup.Addons) }
        val paneFocus = rememberPaneFocus()
        var choice by remember { mutableStateOf<Choice?>(null) }
        val texts = rememberSettingsTexts()
        val nav = remember { FocusRequester() }
        val sections = remember { SettingsGroup.entries.map { FocusRequester() }.toImmutableList() }
        val pane = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            val returning = paneFocus.returnTo != null
            withFrameNanos {}
            // The row focus comes back to takes it as it is laid out; with no such row, the first section has it.
            if (!returning || paneFocus.returnTo != null) {
                paneFocus.returnTo = null
                sections.first().requestFocus()
            }
        }
        val rows =
            remember(group, state, actions, texts) {
                rowsOf(group, state, actions, texts) { choice = it }.toImmutableList()
            }
        Box(modifier.fillMaxSize().drawBehind { drawRect(colors.bg) }.testTag("screen:settings")) {
            Sections(
                group,
                {
                    group = it
                    paneFocus.focused = null
                },
                sections,
                nav,
                pane.takeIf { group == SettingsGroup.Appearance || rows.isNotEmpty() },
                Modifier.padding(start = SidesStart, top = SidesTop),
            )
            Box(
                Modifier.padding(start = PaneStart, top = PaneTop, end = PaneEnd).backToSection(sections[group.ordinal])
            ) {
                if (group == SettingsGroup.Appearance) {
                    AppearanceTvPane(state.appearance, actions, pane)
                } else {
                    SettingsTvPane(group, rows, paneFocus, pane)
                }
            }
            SettingsTvProblem(state.problem, actions, Modifier.align(Alignment.BottomCenter))
            TvTopBar(
                brand = stringResource(R.string.settings_brand),
                destinations = destinations,
                current = TopDestination.Settings,
                onSelect = onSelect,
                navRequester = nav,
                contentRequester = sections.first(),
                modifier = Modifier.padding(top = NavTop),
            )
            choice?.let { open ->
                val close = { choice = null }
                if (open == Choice.CastKey) CastKeyTvDialog(state.castKey, actions, close)
                else ChoiceDialog(open.content(state, actions, texts, close), tv = true, close)
            }
        }
    }
}

@Composable
internal fun SettingsGroup.label(): String =
    stringResource(
        when (this) {
            SettingsGroup.Addons -> R.string.settings_group_addons
            SettingsGroup.Playback -> R.string.settings_group_playback
            SettingsGroup.Subtitles -> R.string.settings_group_subtitles
            SettingsGroup.Appearance -> R.string.settings_group_appearance
            SettingsGroup.About -> R.string.settings_group_about
        }
    )

/**
 * The sections down the left (`.ta-side`): the one shown chosen. Focus on one shows its pane; Right enters the pane at
 * [pane], or, with nothing to focus in it, stays (spatial search would find the top bar).
 */
@Composable
private fun Sections(
    current: SettingsGroup,
    onFocus: (SettingsGroup) -> Unit,
    sections: ImmutableList<FocusRequester>,
    nav: FocusRequester,
    pane: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    val right = Modifier.focusProperties { right = pane ?: FocusRequester.Cancel }
    Column(
        modifier.width(SidesWidth).testTag("settings:categories"),
        verticalArrangement = Arrangement.spacedBy(SidesGap),
    ) {
        SettingsGroup.entries.forEachIndexed { index, group ->
            // Up from the first section goes to the page in the top bar; the others move up the list.
            val up = if (index == 0) Modifier.onPreviewKeyEvent { it.isUp() && nav.requestFocus() } else Modifier
            TvSideTab(
                group.label(),
                chosen = group == current,
                onClick = { onFocus(group) },
                modifier =
                    Modifier.fillMaxWidth()
                        .focusRequester(sections[index])
                        .onFocusChanged { if (it.hasFocus) onFocus(group) }
                        .then(up)
                        .then(right)
                        .testTag("settings:category:${group.name}"),
            )
        }
    }
}

/**
 * Left out of the pane comes back to the [section] it belongs to, never to a neighbour that would change it. The
 * remote's Back is a move of focus out of the pane ([FocusDirection.Exit]); it is refused here, so the press goes on to
 * the app and leaves Settings, as it does from anywhere else on the screen.
 */
private fun Modifier.backToSection(section: FocusRequester): Modifier = focusProperties {
    onExit = {
        when (requestedFocusDirection) {
            FocusDirection.Left -> {
                section.requestFocus()
                cancelFocusChange()
            }
            FocusDirection.Exit -> cancelFocusChange()
            else -> Unit
        }
    }
}
    .focusGroup()

private fun KeyEvent.isUp(): Boolean = type == KeyEventType.KeyDown && key == Key.DirectionUp

/**
 * Which of the pane's rows has focus ([focused], by key; null while a section or the top bar has it), kept with the
 * screen's saved state: a page opened from a row (Backup, adding an add-on) leaves Settings, and when Back shows it
 * again, that row ([returnTo]) takes focus back as it is laid out, once.
 */
@Stable
internal class PaneFocus(focused: String?) {
    var focused: String? by mutableStateOf(focused)
    var returnTo: String? by mutableStateOf(focused)
}

@Composable
private fun rememberPaneFocus(): PaneFocus =
    rememberSaveable(saver = Saver(save = { it.focused }, restore = { PaneFocus(it) })) { PaneFocus(null) }
