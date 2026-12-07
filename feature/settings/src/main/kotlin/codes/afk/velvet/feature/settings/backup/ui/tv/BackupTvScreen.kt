package codes.afk.velvet.feature.settings.backup.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.rememberStillRowInks
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.backup.BackupActions
import codes.afk.velvet.feature.settings.backup.BackupTask
import codes.afk.velvet.feature.settings.backup.BackupUiState
import codes.afk.velvet.feature.settings.backup.LastBackupLine
import codes.afk.velvet.feature.settings.backup.createDetail
import codes.afk.velvet.feature.settings.backup.sentence
import codes.afk.velvet.feature.settings.ui.PaneEyebrow
import codes.afk.velvet.feature.settings.ui.ProblemNote
import codes.afk.velvet.feature.settings.ui.RowContent
import codes.afk.velvet.feature.settings.ui.SettingsRow
import codes.afk.velvet.feature.settings.ui.TvRowInset
import codes.afk.velvet.feature.settings.ui.outset
import codes.afk.velvet.feature.settings.ui.rowLine
import kotlinx.coroutines.delay

// Settings' look on TV: the words at the left, the rows at the right, their words lined up with the eyebrow and their
// focus fill 14 dp past them each side.
private val WordsWidth = 360.dp
private val SidesGap = 48.dp
private val GroupsGap = 24.dp
private val WordsGap = 12.dp
private val FolderGap = 4.dp
private val EyebrowBottom = 10.dp
private val ProblemPadding = 24.dp
private const val PROBLEM_MILLIS = 4_000L

/**
 * The Backup page on TV, in Settings' look: what a backup is and the notes at the left; Create a backup and Restore
 * from a backup as Settings' rows at the right, and the last backup made here under them. Focus starts on Create a
 * backup; Back leaves (a dialog first). Creating opens "Lock your backup", then saves where the device keeps backups:
 * the place the system's picker gives, or Velvet's folder on a TV with no picker, which the page names. Restoring asks
 * the picker for the file, or lists Velvet's folder, then asks for the passphrase. Opened from Setup to restore
 * ([restoreAtOnce]), it asks for the backup as it comes up.
 */
@Composable
internal fun BackupTvScreen(
    state: BackupUiState,
    actions: BackupActions,
    modifier: Modifier = Modifier,
    restoreAtOnce: Boolean = false,
) {
    VelvetTheme(FormFactor.Tv) {
        val colors = VelvetTheme.colors
        var dialog by remember { mutableStateOf<BackupTvDialog?>(null) }
        val create = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            withFrameNanos {}
            create.requestFocus()
        }
        val chooseBackup = {
            if (state.folder == null) {
                actions.onChooseSource { dialog = BackupTvDialog.Restore(it) }
            } else {
                actions.onListFolder()
                dialog = BackupTvDialog.Folder
            }
        }
        RestoredGoesHome(state.restored, actions)
        if (restoreAtOnce && state.place != null) ChooseBackupOnce(chooseBackup)
        Box(modifier.fillMaxSize().drawBehind { drawRect(colors.bg) }.testTag("screen:backup")) {
            Row(
                Modifier.fillMaxSize().padding(VelvetSpacing.tvOverscan),
                horizontalArrangement = Arrangement.spacedBy(SidesGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Words(state.folder)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GroupsGap)) {
                    BackupRows(state, create, { dialog = BackupTvDialog.Lock }, chooseBackup)
                    state.last?.let { LastBackup(it) }
                }
            }
            Problem(state, actions, Modifier.align(Alignment.BottomCenter))
        }
        dialog?.let { open -> BackupTvDialogs(open, state, actions, { dialog = it }) }
    }
}

/**
 * The title, what a backup is, where the backups are kept when there is no picker, and what a lost passphrase costs.
 */
@Composable
private fun Words(folder: String?) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column(
        Modifier.width(WordsWidth).fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(WordsGap, Alignment.CenterVertically),
    ) {
        BasicText(stringResource(R.string.backup_title), style = type.title, color = { colors.fg })
        BasicText(stringResource(R.string.backup_about), style = type.story, color = { colors.fgDim })
        folder?.let {
            Column(Modifier.testTag("backup:folder"), verticalArrangement = Arrangement.spacedBy(FolderGap)) {
                BasicText(stringResource(R.string.backup_folder_note), style = type.story, color = { colors.fg })
                FolderPath(it)
            }
        }
        BasicText(stringResource(R.string.backup_note), style = type.sub, color = { colors.fgDim })
    }
}

/**
 * Create a backup and Restore from a backup, as Settings' rows. Until the page knows where backups are, and while one
 * is under way, OK on them does nothing.
 */
@Composable
private fun BackupRows(state: BackupUiState, create: FocusRequester, onCreate: () -> Unit, onRestore: () -> Unit) {
    val colors = VelvetTheme.colors
    val idle = state.task == BackupTask.Idle && state.place != null
    val saving = state.task == BackupTask.Saving
    Column(Modifier.fillMaxWidth().outset(TvRowInset)) {
        val createRow =
            SettingsRow.Value(
                "create",
                stringResource(if (saving) R.string.backup_saving else R.string.backup_create),
                stringResource(state.createDetail),
                "",
                chevron = idle,
            )
        TvListRow(
            onClick = { if (idle) onCreate() },
            modifier = Modifier.fillMaxWidth().rowLine(colors).focusRequester(create).testTag("backup:create"),
        ) { inks ->
            RowContent(createRow, inks)
        }
        val restoreRow =
            SettingsRow.Value(
                "restore",
                stringResource(R.string.backup_restore),
                stringResource(R.string.backup_restore_detail),
                "",
                chevron = idle,
            )
        TvListRow(
            onClick = { if (idle) onRestore() },
            modifier = Modifier.fillMaxWidth().rowLine(colors).testTag("backup:restore"),
        ) { inks ->
            RowContent(restoreRow, inks)
        }
    }
}

/** The last backup made here: when, then the file's name and how many add-ons it holds. Only to be read. */
@Composable
private fun LastBackup(last: LastBackupLine) {
    val addons = pluralStringResource(R.plurals.backup_addons, last.addons, last.addons)
    val detail =
        if (last.name.isEmpty()) stringResource(R.string.backup_last_detail_unnamed, addons)
        else stringResource(R.string.backup_last_detail, last.name, addons)
    Column(Modifier.fillMaxWidth().testTag("backup:last")) {
        PaneEyebrow(stringResource(R.string.backup_last), Modifier.padding(bottom = EyebrowBottom))
        Box(Modifier.fillMaxWidth().outset(TvRowInset).rowLine(VelvetTheme.colors)) {
            RowContent(SettingsRow.Value("last", last.at, detail, "", chevron = false), rememberStillRowInks())
        }
    }
}

/** Opened to restore: asks for the backup as the page comes up, once (not again when the page is shown again). */
@Composable
private fun ChooseBackupOnce(chooseBackup: () -> Unit) {
    var asked by rememberSaveable { mutableStateOf(false) }
    val choose = rememberUpdatedState(chooseBackup)
    LaunchedEffect(Unit) {
        if (!asked) {
            asked = true
            choose.value()
        }
    }
}

/** A restore is done: the dialog goes and the app goes home, once. */
@Composable
private fun RestoredGoesHome(restored: Boolean, actions: BackupActions) {
    val current = rememberUpdatedState(actions)
    LaunchedEffect(restored) { if (restored) current.value.onRestored() }
}

/**
 * A line at the bottom when saving did not work; it goes by itself after a few seconds. A restore's are on its dialog.
 */
@Composable
private fun Problem(state: BackupUiState, actions: BackupActions, modifier: Modifier = Modifier) {
    val problem = state.problem?.takeUnless { it.duringRestore } ?: return
    val current = rememberUpdatedState(actions)
    LaunchedEffect(problem) {
        delay(PROBLEM_MILLIS)
        current.value.onProblemShown()
    }
    ProblemNote(stringResource(problem.sentence), modifier.padding(ProblemPadding).testTag("backup:problem"))
}
