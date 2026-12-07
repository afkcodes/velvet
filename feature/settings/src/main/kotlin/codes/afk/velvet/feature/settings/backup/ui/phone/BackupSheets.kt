package codes.afk.velvet.feature.settings.backup.ui.phone

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ButtonSize
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PassphraseField
import codes.afk.velvet.core.designsystem.phone.PassphraseMatched
import codes.afk.velvet.core.designsystem.phone.PassphraseReveal
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.backup.BackupActions
import codes.afk.velvet.feature.settings.backup.BackupTask
import codes.afk.velvet.feature.settings.backup.BackupUiState
import codes.afk.velvet.feature.settings.backup.PassphraseCheck
import codes.afk.velvet.feature.settings.backup.checkPassphrase
import codes.afk.velvet.feature.settings.backup.hint
import codes.afk.velvet.feature.settings.backup.sentence
import codes.afk.velvet.feature.settings.backup.toChars

/** What each sheet is about, so the page and its tests can tell whether it is up. */
internal const val LOCK_SHEET = "backup:lock"
internal const val RESTORE_SHEET = "backup:restore"
internal const val FOLDER_SHEET = "backup:folder"

// `.pfield`: 12 dp under what is above, 20 dp in. `.hint2`: 10 dp under, 24 dp in, its warning glyph 14 dp and 6 dp
// from its words. `.cta2`: 22 dp under, 20 dp in, 6 dp above the sheet's foot.
private val FieldTop = 12.dp
private val Side = 20.dp
private val HintTop = 10.dp
private val HintSide = 24.dp
private val HintGlyph = 14.dp
private val HintGap = 6.dp
private val ActionTop = 22.dp
private val ActionFoot = 6.dp

/** How the page raises its sheets: locking a new backup, and choosing one to restore (then its passphrase). */
@Immutable internal class BackupSheets(val showLock: () -> Unit, val chooseBackup: () -> Unit)

/**
 * The page's sheets, the app's one sheet ([LocalSheet]): "Lock your backup" asks for a passphrase twice before the
 * picker asks where the backup goes; restoring asks the picker for the file, then this sheet for its passphrase, once.
 * On a device with no picker ([BackupUiState.folder]) the backup goes straight into Velvet's folder, and restoring
 * lists that folder on a sheet first. The fields live here, never in the state; they are emptied each time a sheet
 * comes up and once a backup is saved.
 */
@Composable
internal fun rememberBackupSheets(state: () -> BackupUiState, actions: BackupActions): BackupSheets {
    val sheet = LocalSheet.current
    val current = rememberUpdatedState(state)
    val first = rememberTextFieldState()
    val second = rememberTextFieldState()
    val passphrase = rememberTextFieldState()
    return remember(sheet, actions) {
        val now = { current.value() }
        val askPassphrase: (String) -> Unit = { source ->
            passphrase.clearText()
            sheet?.show(restoreSheet(source, passphrase, now, actions))
        }
        BackupSheets(
            showLock = {
                first.clearText()
                second.clearText()
                sheet?.show(
                    SheetContent(
                        head = { Title(R.string.backup_lock_title, R.string.backup_lock_line) },
                        body = { LockBody(first, second, now, actions, sheet) },
                        tag = LOCK_SHEET,
                    )
                )
            },
            chooseBackup = {
                if (now().folder == null) {
                    actions.onChooseSource(askPassphrase)
                } else {
                    actions.onListFolder()
                    sheet?.show(
                        SheetContent(
                            head = { Title(R.string.backup_folder_title, R.string.backup_folder_line) },
                            body = { FolderBody(now, actions::onListFolder, askPassphrase) },
                            tag = FOLDER_SHEET,
                        )
                    )
                }
            },
        )
    }
}

/** The chosen backup's passphrase, on a sheet whose problem goes with it. */
private fun restoreSheet(
    source: String,
    passphrase: TextFieldState,
    state: () -> BackupUiState,
    actions: BackupActions,
): SheetContent =
    SheetContent(
        head = { Title(R.string.backup_open_title, R.string.backup_open_line) },
        body = { RestoreBody(passphrase, state) { actions.onRestore(source, passphrase.text.toChars()) } },
        tag = RESTORE_SHEET,
        // A restore's problem belongs to its sheet: it goes with it.
        onDismissed = actions::onProblemShown,
    )

@Composable
private fun Title(@StringRes title: Int, @StringRes line: Int) {
    SheetTitle(stringResource(title), line = stringResource(line))
}

/**
 * `m-backupsheet.html`: the passphrase and the same again, shown or hidden together, the tick once they match, what is
 * still needed, and Save backup, which asks where the file goes and then saves it there (or, with no picker, saves it
 * into Velvet's folder).
 */
@Composable
private fun LockBody(
    first: TextFieldState,
    second: TextFieldState,
    state: () -> BackupUiState,
    actions: BackupActions,
    sheet: SheetState,
) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    var insisted by remember { mutableStateOf(false) }
    val check by remember { derivedStateOf { checkPassphrase(first.text, second.text) } }
    val saved = {
        first.clearText()
        second.clearText()
        sheet.dismiss()
    }
    val save: () -> Unit = {
        when {
            check != PassphraseCheck.Ready -> {
                insisted = true
            }
            state().folder != null -> {
                actions.onSaveInFolder(first.text.toChars())
                saved()
            }
            else ->
                actions.onChooseTarget(state().fileName) { target ->
                    actions.onSave(target, first.text.toChars())
                    saved()
                }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        PassphraseField(
            first,
            stringResource(R.string.backup_passphrase),
            Modifier.padding(start = Side, end = Side, top = FieldTop).testTag("backup:passphrase"),
            revealed = revealed,
        ) {
            PassphraseReveal(revealed, stringResource(R.string.backup_show_passphrase), { revealed = !revealed })
        }
        PassphraseField(
            second,
            stringResource(R.string.backup_passphrase_again),
            Modifier.padding(start = Side, end = Side, top = FieldTop).testTag("backup:passphrase-again"),
            revealed = revealed,
            imeAction = ImeAction.Done,
            onImeAction = save,
        ) {
            if (check == PassphraseCheck.Ready) PassphraseMatched(stringResource(R.string.backup_passphrases_match))
        }
        Hint(stringResource(check.hint), warns = insisted && check != PassphraseCheck.Ready)
        Action(R.string.backup_save, VelvetGlyph.Download, busy = false, onClick = save, tag = "backup:save")
    }
}

/** The chosen backup's passphrase, once; why it did not open, when it did not; and Restore. */
@Composable
private fun RestoreBody(passphrase: TextFieldState, state: () -> BackupUiState, onRestore: () -> Unit) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    val restoring = state().task == BackupTask.Restoring
    val problem = state().problem?.takeIf { it.duringRestore }
    Column(Modifier.fillMaxWidth()) {
        PassphraseField(
            passphrase,
            stringResource(R.string.backup_passphrase),
            Modifier.padding(start = Side, end = Side, top = FieldTop).testTag("backup:open-passphrase"),
            revealed = revealed,
            imeAction = ImeAction.Done,
            onImeAction = { if (!restoring) onRestore() },
        ) {
            PassphraseReveal(revealed, stringResource(R.string.backup_show_passphrase), { revealed = !revealed })
        }
        problem?.let { Hint(stringResource(it.sentence), warns = true) }
        Action(
            R.string.backup_open_action,
            VelvetGlyph.LockOpen,
            busy = restoring,
            onClick = onRestore,
            tag = "backup:open",
        )
    }
}

/**
 * What is still needed, in the dim ink; or, when it [warns], what went wrong, in the ink beside a warning in the
 * warning's ink.
 */
@Composable
private fun Hint(text: String, warns: Boolean) {
    val colors = VelvetTheme.colors
    Row(
        Modifier.padding(start = HintSide, end = HintSide, top = HintTop).testTag("backup:hint"),
        horizontalArrangement = Arrangement.spacedBy(HintGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (warns) VelvetIcon(VelvetGlyph.Warning, null, Modifier.size(HintGlyph), tint = colors.warningText)
        BasicText(text, style = VelvetTheme.type.sub, color = { if (warns) colors.fg else colors.fgDim })
    }
}

/** The sheet's one action: Hanji's large ink button across it, and the sheet's foot under it. */
@Composable
internal fun Action(@StringRes label: Int, icon: VelvetGlyph, busy: Boolean, onClick: () -> Unit, tag: String) {
    Column(Modifier.fillMaxWidth().padding(start = Side, end = Side, top = ActionTop)) {
        PillButton(
            stringResource(label),
            onClick,
            Modifier.fillMaxWidth().testTag(tag),
            kind = ButtonKind.Primary,
            size = ButtonSize.Large,
            icon = icon,
            busy = busy,
        )
        Spacer(Modifier.height(ActionFoot + sheetFoot()))
    }
}
