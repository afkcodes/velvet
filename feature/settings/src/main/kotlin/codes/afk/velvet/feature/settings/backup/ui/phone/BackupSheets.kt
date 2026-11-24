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
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PassphraseField
import codes.afk.velvet.core.designsystem.phone.PassphraseMatched
import codes.afk.velvet.core.designsystem.phone.PassphraseReveal
import codes.afk.velvet.core.designsystem.phone.PlayPill
import codes.afk.velvet.core.designsystem.phone.PlayPillSize
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.backup.BackupActions
import codes.afk.velvet.feature.settings.backup.BackupProblem
import codes.afk.velvet.feature.settings.backup.BackupTask
import codes.afk.velvet.feature.settings.backup.BackupUiState
import codes.afk.velvet.feature.settings.backup.PassphraseCheck
import codes.afk.velvet.feature.settings.backup.checkPassphrase

/** What each sheet is about, so the page and its tests can tell whether it is up. */
internal const val LOCK_SHEET = "backup:lock"
internal const val RESTORE_SHEET = "backup:restore"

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
 * The page's two sheets, the app's one sheet ([LocalSheet]): "Lock your backup" asks for a passphrase twice before the
 * picker asks where the backup goes; restoring asks the picker for the file, then this sheet for its passphrase, once.
 * The fields live here, never in the state; they are emptied each time a sheet comes up and once a backup is saved.
 */
@Composable
internal fun rememberBackupSheets(state: () -> BackupUiState, actions: BackupActions): BackupSheets {
    val sheet = LocalSheet.current
    val current = rememberUpdatedState(state)
    val first = rememberTextFieldState()
    val second = rememberTextFieldState()
    val passphrase = rememberTextFieldState()
    return remember(sheet, actions) {
        BackupSheets(
            showLock = {
                first.clearText()
                second.clearText()
                sheet?.show(
                    SheetContent(
                        head = { Title(R.string.backup_lock_title, R.string.backup_lock_line) },
                        body = { LockBody(first, second, { current.value().fileName }, actions, sheet) },
                        tag = LOCK_SHEET,
                    )
                )
            },
            chooseBackup = {
                actions.onChooseSource { source ->
                    passphrase.clearText()
                    sheet?.show(
                        SheetContent(
                            head = { Title(R.string.backup_open_title, R.string.backup_open_line) },
                            body = {
                                RestoreBody(passphrase, { current.value() }) {
                                    actions.onRestore(source, passphrase.text.toChars())
                                }
                            },
                            tag = RESTORE_SHEET,
                            // A restore's problem belongs to its sheet: it goes with it.
                            onDismissed = actions::onProblemShown,
                        )
                    )
                }
            },
        )
    }
}

@Composable
private fun Title(@StringRes title: Int, @StringRes line: Int) {
    SheetTitle(stringResource(title), line = stringResource(line))
}

/**
 * `m-backupsheet.html`: the passphrase and the same again, shown or hidden together, the tick once they match, what is
 * still needed, and Save backup, which asks where the file goes and then saves it there.
 */
@Composable
private fun LockBody(
    first: TextFieldState,
    second: TextFieldState,
    fileName: () -> String,
    actions: BackupActions,
    sheet: SheetState,
) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    var insisted by remember { mutableStateOf(false) }
    val check by remember { derivedStateOf { checkPassphrase(first.text, second.text) } }
    val save = {
        if (check == PassphraseCheck.Ready) {
            actions.onChooseTarget(fileName()) { target ->
                actions.onSave(target, first.text.toChars())
                first.clearText()
                second.clearText()
                sheet.dismiss()
            }
        } else {
            insisted = true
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
        Action(R.string.backup_save, RemixIcon.Download, busy = false, onClick = save, tag = "backup:save")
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
            RemixIcon.LockOpen,
            busy = restoring,
            onClick = onRestore,
            tag = "backup:open",
        )
    }
}

/** `.hint2`: what is still needed, quiet; or, when it [warns], what went wrong, in Bone beside a warning. */
@Composable
private fun Hint(text: String, warns: Boolean) {
    Row(
        Modifier.padding(start = HintSide, end = HintSide, top = HintTop).testTag("backup:hint"),
        horizontalArrangement = Arrangement.spacedBy(HintGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (warns) VelvetIcon(RemixIcon.Warning, null, Modifier.size(HintGlyph), tint = VelvetColors.warn)
        val style = VelvetTheme.typography.note
        BasicText(text, style = if (warns) style.copy(color = VelvetColors.fg) else style)
    }
}

/** `.cta2`: the sheet's one action, the white pill across it, and the sheet's foot under it. */
@Composable
private fun Action(@StringRes label: Int, icon: RemixIcon, busy: Boolean, onClick: () -> Unit, tag: String) {
    Column(Modifier.fillMaxWidth().padding(start = Side, end = Side, top = ActionTop)) {
        PlayPill(
            stringResource(label),
            onClick,
            Modifier.fillMaxWidth().testTag(tag),
            busy = busy,
            size = PlayPillSize.Wide,
            icon = icon,
        )
        Spacer(Modifier.height(ActionFoot + sheetFoot()))
    }
}

/** The words of [PassphraseCheck] under the fields. */
@get:StringRes
private val PassphraseCheck.hint: Int
    get() =
        when (this) {
            PassphraseCheck.TooShort -> R.string.backup_hint_short
            PassphraseCheck.TypeAgain -> R.string.backup_hint_again
            PassphraseCheck.Mismatch -> R.string.backup_hint_mismatch
            PassphraseCheck.Ready -> R.string.backup_hint_ready
        }

/** The one sentence that says [BackupProblem]. */
@get:StringRes
internal val BackupProblem.sentence: Int
    get() =
        when (this) {
            BackupProblem.CouldNotSave -> R.string.backup_problem_save
            BackupProblem.NoPicker -> R.string.backup_problem_no_picker
            BackupProblem.NotABackup -> R.string.backup_problem_not_a_backup
            BackupProblem.Damaged -> R.string.backup_problem_damaged
            BackupProblem.WrongPassphrase -> R.string.backup_problem_wrong_passphrase
            BackupProblem.Newer -> R.string.backup_problem_newer
            BackupProblem.CouldNotRestore -> R.string.backup_problem_restore
        }

/** The characters typed, as a fresh array the repository wipes once used. */
private fun CharSequence.toChars(): CharArray = CharArray(length) { this[it] }
