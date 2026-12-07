package codes.afk.velvet.feature.settings.ui.tv

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.SettingsProblem
import codes.afk.velvet.feature.settings.ui.PaneEyebrow
import codes.afk.velvet.feature.settings.ui.ProblemNote
import codes.afk.velvet.feature.settings.ui.RowContent
import codes.afk.velvet.feature.settings.ui.SettingsGroup
import codes.afk.velvet.feature.settings.ui.SettingsRow
import codes.afk.velvet.feature.settings.ui.TvRowInset
import codes.afk.velvet.feature.settings.ui.contentType
import codes.afk.velvet.feature.settings.ui.outset
import codes.afk.velvet.feature.settings.ui.rowLine
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay

private val EyebrowBottom = 10.dp

/** Room around the rows for their focus ring (2 dp outside), which the list would otherwise clip. */
private val RingRoom = 4.dp
private val ListFoot = 24.dp
private val ProblemPadding = 24.dp
private const val PROBLEM_MILLIS = 4_000L

/**
 * One section's rows on TV (the mock's `.ta-row`), under its eyebrow: a lazy list, each row with a hairline over it,
 * its words lined up with the eyebrow and its focus fill 14 dp past them each side. [entry] is the list's: focus comes
 * into it at the row it last had, else the first. A row's focus is kept in [paneFocus], so the row a page was opened
 * from takes focus back when the page closes.
 */
@Composable
internal fun SettingsTvPane(
    group: SettingsGroup,
    rows: ImmutableList<SettingsRow>,
    paneFocus: PaneFocus,
    entry: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        PaneEyebrow(group.label(), Modifier.padding(bottom = EyebrowBottom))
        LazyColumn(
            Modifier.fillMaxWidth()
                .outset(TvRowInset + RingRoom)
                .focusRequester(entry)
                .focusRestorer()
                .testTag("settings:pane"),
            contentPadding = PaddingValues(start = RingRoom, end = RingRoom, top = RingRoom, bottom = ListFoot),
        ) {
            items(rows, key = { it.key }, contentType = { it.contentType }) { row -> TvRow(row, paneFocus) }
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
                .rowLine(VelvetTheme.colors)
                .focusRequester(self)
                .onFocusChanged { if (it.hasFocus) paneFocus.focused = row.key }
                .testTag("settings:${row.key}"),
    ) { inks ->
        RowContent(row, inks)
    }
}

/** A line at the bottom when something could not be saved; it goes by itself after a few seconds. */
@Composable
internal fun SettingsTvProblem(problem: SettingsProblem?, actions: SettingsActions, modifier: Modifier = Modifier) {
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
        modifier.padding(ProblemPadding).testTag("settings:problem"),
    )
}
