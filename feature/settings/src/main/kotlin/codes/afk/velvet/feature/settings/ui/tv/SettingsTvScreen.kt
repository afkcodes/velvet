package codes.afk.velvet.feature.settings.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvLiftSurface
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.core.ui.TvTopBar
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.SettingsProblem
import codes.afk.velvet.feature.settings.SettingsUiState
import codes.afk.velvet.feature.settings.cast.ui.tv.CastKeyTvDialog
import codes.afk.velvet.feature.settings.ui.Choice
import codes.afk.velvet.feature.settings.ui.ChoiceDialog
import codes.afk.velvet.feature.settings.ui.RowContent
import codes.afk.velvet.feature.settings.ui.SettingsGroup
import codes.afk.velvet.feature.settings.ui.SettingsRow
import codes.afk.velvet.feature.settings.ui.content
import codes.afk.velvet.feature.settings.ui.rememberSettingsTexts
import codes.afk.velvet.feature.settings.ui.rowsOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

private val NavTop = 19.dp
private val PanesTop = 96.dp
private val CategoriesWidth = 230.dp
private val PaneStart = 320.dp
private val CategoryShape = RoundedCornerShape(10.dp)
private const val PROBLEM_MILLIS = 4_000L

/**
 * Settings on TV: the categories at the left, the rows of the one in focus on a card at the right. Moving down the
 * categories shows each one's rows; Right enters them, OK changes a value (a choice opens a list), flips a switch or
 * opens a page (Backup, adding an add-on), Back from which brings focus back to that row. Up from the first category
 * goes to the top bar and Down from the top bar returns here.
 */
@Composable
internal fun SettingsTvScreen(
    state: SettingsUiState,
    destinations: ImmutableList<TopDestination>,
    actions: SettingsActions,
    onSelect: (TopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Tv, VelvetTheme.focusStyle) {
        // Kept with the screen's saved state, so a page opened from a row comes back to the same pane and row.
        var group by rememberSaveable { mutableStateOf(SettingsGroup.Addons) }
        val paneFocus = rememberPaneFocus()
        var choice by remember { mutableStateOf<Choice?>(null) }
        val texts = rememberSettingsTexts()
        val nav = remember { FocusRequester() }
        val firstCategory = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            val returning = paneFocus.returnTo != null
            withFrameNanos {}
            // The row focus comes back to takes it as it is laid out; with no such row, the first category has it.
            if (!returning || paneFocus.returnTo != null) {
                paneFocus.returnTo = null
                firstCategory.requestFocus()
            }
        }
        val rows =
            remember(group, state, actions, texts) {
                rowsOf(group, state, actions, texts) { choice = it }.toImmutableList()
            }
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:settings")) {
            Categories(
                group,
                {
                    group = it
                    paneFocus.focused = null
                },
                firstCategory,
                nav,
                paneHasRows = rows.isNotEmpty(),
                Modifier.padding(start = VelvetSpacing.tvEdge, top = PanesTop),
            )
            Pane(
                group,
                rows,
                paneFocus,
                Modifier.padding(start = PaneStart, top = PanesTop, end = VelvetSpacing.tvEdge),
            )
            Problem(state.problem, actions, Modifier.align(Alignment.BottomCenter))
            TvTopBar(
                brand = stringResource(R.string.settings_brand),
                destinations = destinations,
                current = TopDestination.Settings,
                onSelect = onSelect,
                navRequester = nav,
                contentRequester = firstCategory,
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
private fun SettingsGroup.label(): String =
    stringResource(
        when (this) {
            SettingsGroup.Addons -> R.string.settings_group_addons
            SettingsGroup.Playback -> R.string.settings_group_playback
            SettingsGroup.Subtitles -> R.string.settings_group_subtitles
            SettingsGroup.Appearance -> R.string.settings_group_appearance
            SettingsGroup.About -> R.string.settings_group_about
        }
    )

@Composable
private fun Categories(
    current: SettingsGroup,
    onFocus: (SettingsGroup) -> Unit,
    first: FocusRequester,
    nav: FocusRequester,
    paneHasRows: Boolean,
    modifier: Modifier = Modifier,
) {
    // Right enters the rows of the category in focus; with none, spatial search would find the top bar, so it stays.
    val right = if (paneHasRows) Modifier else Modifier.focusProperties { right = FocusRequester.Cancel }
    Column(
        modifier.width(CategoriesWidth).testTag("settings:categories"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SettingsGroup.entries.forEachIndexed { index, group ->
            // Up from the first category goes to the page in the top bar; the others move up the list.
            val up =
                if (index == 0) Modifier.focusRequester(first).onPreviewKeyEvent { it.isUp() && nav.requestFocus() }
                else Modifier
            Category(
                group.label(),
                group == current,
                { onFocus(group) },
                up.then(right).testTag("settings:category:${group.name}"),
            )
        }
    }
}

/** One category: white with page-coloured text while it has focus, a quiet fill while its rows are shown. */
@Composable
private fun Category(label: String, current: Boolean, onFocus: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    TvLiftSurface(
        onClick = onFocus,
        shape = CategoryShape,
        modifier =
            modifier.fillMaxWidth().height(44.dp).onFocusChanged {
                focused = it.hasFocus
                if (it.hasFocus) onFocus()
            },
    ) {
        val fill = if (focused) VelvetColors.action else if (current) VelvetColors.pill else Color.Transparent
        Box(
            Modifier.fillMaxSize().background(fill, CategoryShape).padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicText(
                label,
                style =
                    VelvetTheme.typography.cardTitle.copy(
                        fontWeight = FontWeight.Medium,
                        color =
                            if (focused) VelvetColors.onAction else if (current) VelvetColors.fg else VelvetColors.fg2,
                    ),
            )
        }
    }
}

@Composable
private fun Pane(
    group: SettingsGroup,
    rows: ImmutableList<SettingsRow>,
    paneFocus: PaneFocus,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        BasicText(
            group.label().uppercase(),
            Modifier.padding(start = 4.dp, bottom = 10.dp),
            style = VelvetTheme.typography.eyebrow.copy(color = VelvetColors.fg3),
        )
        LazyColumn(
            Modifier.fillMaxWidth().background(VelvetColors.card, VelvetShapes.group).testTag("settings:pane"),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
        ) {
            items(rows, key = { it.key }) { row -> TvRow(row, paneFocus) }
        }
    }
}

@Composable
private fun TvRow(row: SettingsRow, paneFocus: PaneFocus) {
    val click: () -> Unit =
        when (row) {
            is SettingsRow.Value -> row.onClick
            is SettingsRow.Toggle -> ({ row.onToggle(!row.on) })
            is SettingsRow.Add -> row.onClick
        }
    val enabled = row !is SettingsRow.Value || row.chevron
    val self = remember { FocusRequester() }
    if (paneFocus.returnTo == row.key) {
        LaunchedEffect(Unit) {
            self.requestFocus()
            paneFocus.returnTo = null
        }
    }
    TvListRow(
        onClick = if (enabled) click else ({}),
        modifier =
            Modifier.fillMaxWidth()
                .focusRequester(self)
                .onFocusChanged { if (it.hasFocus) paneFocus.focused = row.key }
                .testTag("settings:${row.key}"),
    ) {
        RowContent(row)
    }
}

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
            .padding(VelvetSpacing.xl)
            .background(VelvetColors.card, VelvetShapes.group)
            .padding(VelvetSpacing.lg)
            .testTag("settings:problem"),
        style = VelvetTheme.typography.body.copy(color = VelvetColors.fg),
    )
}

private fun KeyEvent.isUp(): Boolean = type == KeyEventType.KeyDown && key == Key.DirectionUp

/**
 * Which of the pane's rows has focus ([focused], by key; null while a category or the top bar has it), kept with the
 * screen's saved state: a page opened from a row (Backup, adding an add-on) leaves Settings, and when Back shows it
 * again, that row ([returnTo]) takes focus back as it is laid out, once.
 */
@Stable
private class PaneFocus(focused: String?) {
    var focused: String? by mutableStateOf(focused)
    var returnTo: String? by mutableStateOf(focused)
}

@Composable
private fun rememberPaneFocus(): PaneFocus =
    rememberSaveable(saver = Saver(save = { it.focused }, restore = { PaneFocus(it) })) { PaneFocus(null) }
