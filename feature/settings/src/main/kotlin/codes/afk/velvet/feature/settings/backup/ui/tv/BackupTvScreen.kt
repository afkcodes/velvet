package codes.afk.velvet.feature.settings.backup.ui.tv

import androidx.compose.foundation.background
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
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
import codes.afk.velvet.feature.settings.ui.RowContent
import codes.afk.velvet.feature.settings.ui.SettingsRow
import kotlinx.coroutines.delay

// Settings' look on TV: the words at the left, the rows on a card at the right.
private val WordsWidth = 360.dp
private val RowsPadding = 12.dp
private const val PROBLEM_MILLIS = 4_000L

/**
 * The Backup page on TV, in Settings' look: what a backup is and the notes at the left; Create a backup and Restore
 * from a backup on a card at the right, and the last backup made here under them. Focus starts on Create a backup; Back
 * leaves (a dialog first). Creating opens "Lock your backup", then saves where the device keeps backups: the place the
 * system's picker gives, or Velvet's folder on a TV with no picker, which the page names. Restoring asks the picker for
 * the file, or lists Velvet's folder, then asks for the passphrase. Opened from Setup to restore ([restoreAtOnce]), it
 * asks for the backup as it comes up.
 */
@Composable
internal fun BackupTvScreen(
    state: BackupUiState,
    actions: BackupActions,
    modifier: Modifier = Modifier,
    restoreAtOnce: Boolean = false,
) {
    VelvetTheme(FormFactor.Tv, VelvetTheme.focusStyle) {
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
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:backup")) {
            Row(
                Modifier.fillMaxSize().padding(VelvetSpacing.tvOverscan),
                horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.xxl),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Words(state.folder)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xl)) {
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
    val typography = VelvetTheme.typography
    Column(
        Modifier.width(WordsWidth).fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md, Alignment.CenterVertically),
    ) {
        BasicText(stringResource(R.string.backup_title), style = typography.pageTitle)
        BasicText(stringResource(R.string.backup_about), style = typography.body)
        folder?.let {
            Column(Modifier.testTag("backup:folder"), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xs)) {
                BasicText(
                    stringResource(R.string.backup_folder_note),
                    style = typography.body.copy(color = VelvetColors.fg),
                )
                FolderPath(it)
            }
        }
        BasicText(stringResource(R.string.backup_note), style = typography.meta)
    }
}

/**
 * Create a backup and Restore from a backup, as Settings' rows. Until the page knows where backups are, and while one
 * is under way, OK on them does nothing.
 */
@Composable
private fun BackupRows(state: BackupUiState, create: FocusRequester, onCreate: () -> Unit, onRestore: () -> Unit) {
    val idle = state.task == BackupTask.Idle && state.place != null
    val saving = state.task == BackupTask.Saving
    Column(
        Modifier.fillMaxWidth()
            .background(VelvetColors.card, VelvetShapes.group)
            .padding(horizontal = VelvetSpacing.xl, vertical = RowsPadding)
    ) {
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
            modifier = Modifier.fillMaxWidth().focusRequester(create).testTag("backup:create"),
        ) {
            RowContent(createRow)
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
            modifier = Modifier.fillMaxWidth().testTag("backup:restore"),
        ) {
            RowContent(restoreRow)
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
        BasicText(
            stringResource(R.string.backup_last).uppercase(),
            Modifier.padding(start = VelvetSpacing.xs, bottom = VelvetSpacing.sm),
            style = VelvetTheme.typography.eyebrow.copy(color = VelvetColors.fg3),
        )
        Box(
            Modifier.fillMaxWidth()
                .background(VelvetColors.card, VelvetShapes.group)
                .padding(horizontal = VelvetSpacing.xl, vertical = RowsPadding)
        ) {
            RowContent(SettingsRow.Value("last", last.at, detail, "", chevron = false))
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
    BasicText(
        stringResource(problem.sentence),
        modifier
            .padding(VelvetSpacing.xl)
            .background(VelvetColors.card, VelvetShapes.group)
            .padding(VelvetSpacing.lg)
            .testTag("backup:problem"),
        style = VelvetTheme.typography.body.copy(color = VelvetColors.fg),
    )
}
