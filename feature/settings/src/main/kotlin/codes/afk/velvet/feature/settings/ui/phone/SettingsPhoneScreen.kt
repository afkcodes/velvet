package codes.afk.velvet.feature.settings.ui.phone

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
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.PageTitle
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.SettingsProblem
import codes.afk.velvet.feature.settings.SettingsUiState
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

private val Gutter = VelvetSpacing.xl
private val Hairline = VelvetColors.line
private const val PROBLEM_MILLIS = 4_000L

/** A row's content stands 16 dp in from the card. */
private val RowInset = 16.dp

/** The groups of the phone's one page: the subtitle rows belong to Playback, and Appearance is for TV. */
private val PhoneGroups =
    listOf(
        R.string.settings_group_addons to listOf(SettingsGroup.Addons),
        R.string.settings_group_playback to listOf(SettingsGroup.Playback, SettingsGroup.Subtitles),
        R.string.settings_group_about to listOf(SettingsGroup.About),
    )

/**
 * Settings on the phone: the page title, then grouped lists on cards (add-ons, playback, about), each row a tap away
 * from its choice. It opens from Home's top row, with no tab bar over it.
 */
@Composable
internal fun SettingsPhoneScreen(state: SettingsUiState, actions: SettingsActions, modifier: Modifier = Modifier) {
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        var choice by remember { mutableStateOf<Choice?>(null) }
        val texts = rememberSettingsTexts()
        val backdrop = rememberBackdrop()
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:settings")) {
            LazyColumn(Modifier.fillMaxSize().backdropSource(backdrop).testTag("settings:list")) {
                item(key = "title") {
                    PageTitle(
                        stringResource(R.string.settings_title),
                        Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            .padding(start = Gutter, top = 14.dp)
                            .pagePart(0, wordsOnly = true),
                    )
                }
                PhoneGroups.forEachIndexed { index, (title, groups) ->
                    item(key = "group$title") {
                        val rows = groups.flatMap { rowsOf(it, state, actions, texts) { next -> choice = next } }
                        Group(stringResource(title), rows.toImmutableList(), Modifier.pagePart(index + 1))
                    }
                }
                // Settings opens from Home's top row, with no tab bar: the end clears the system navigation.
                item(key = "end") { Spacer(Modifier.navigationBarsPadding().height(VelvetSpacing.xl)) }
            }
            StatusBarStrip(backdrop)
            Problem(state.problem, actions, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            choice?.let { open ->
                ChoiceDialog(open.content(state, actions, texts) { choice = null }, tv = false) { choice = null }
            }
        }
    }
}

@Composable
private fun Group(title: String, rows: ImmutableList<SettingsRow>, modifier: Modifier = Modifier) {
    Column(modifier.padding(start = Gutter, end = Gutter, top = 26.dp)) {
        BasicText(
            title.uppercase(),
            Modifier.padding(start = 4.dp, bottom = 10.dp),
            style = VelvetTheme.typography.eyebrow.copy(color = VelvetColors.fg3),
        )
        Column(Modifier.fillMaxWidth().background(VelvetColors.card, VelvetShapes.group)) {
            rows.forEachIndexed { index, row ->
                ListRow(row, divider = index > 0)
            }
        }
    }
}

@Composable
private fun ListRow(row: SettingsRow, divider: Boolean) {
    val click: (() -> Unit)? =
        when (row) {
            is SettingsRow.Value -> if (row.chevron) row.onClick else null
            is SettingsRow.Toggle -> ({ row.onToggle(!row.on) })
            is SettingsRow.Add -> row.onClick
        }
    val press = remember { PressSource() }
    // A row washes as Uta's rows do, 8 dp outside its content and inside the card.
    val tap = if (click != null) Modifier.rowPress(click, contentInset = RowInset, source = press) else Modifier
    // The hairline is drawn inside the row's 56 dp, as the mockup's border-top is, so rows keep a 56 dp pitch.
    val line =
        if (divider) Modifier.drawBehind { drawRect(Hairline, size = Size(size.width, 1.dp.toPx())) } else Modifier
    RowContent(row, Modifier.testTag("settings:${row.key}").then(line).then(tap), press)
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
