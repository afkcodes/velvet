package codes.afk.velvet.feature.settings.backup

import androidx.annotation.StringRes
import codes.afk.velvet.feature.settings.R

// What the Backup page says, the same on the phone and on TV.

/** The words of [PassphraseCheck] under the fields. */
@get:StringRes
internal val PassphraseCheck.hint: Int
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
            BackupProblem.CouldNotSaveInFolder -> R.string.backup_problem_save_folder
            BackupProblem.NoPicker -> R.string.backup_problem_no_picker
            BackupProblem.NotABackup -> R.string.backup_problem_not_a_backup
            BackupProblem.Damaged -> R.string.backup_problem_damaged
            BackupProblem.WrongPassphrase -> R.string.backup_problem_wrong_passphrase
            BackupProblem.Newer -> R.string.backup_problem_newer
            BackupProblem.CouldNotRestore -> R.string.backup_problem_restore
        }

/** What "Create a backup" says it does: choose a place with the picker, or save into Velvet's folder. */
@get:StringRes
internal val BackupUiState.createDetail: Int
    get() = if (folder != null) R.string.backup_create_detail_folder else R.string.backup_create_detail

/** The characters typed, as a fresh array the repository wipes once used. */
internal fun CharSequence.toChars(): CharArray = CharArray(length) { this[it] }
