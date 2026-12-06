package codes.afk.velvet.feature.settings.backup

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.common.BackupFault
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.BackupPlace
import codes.afk.velvet.core.model.FolderBackup
import codes.afk.velvet.core.model.LastBackup
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** What the page is doing. */
internal enum class BackupTask {
    Idle,

    /** Locking a backup and writing it where the viewer chose. */
    Saving,

    /** Opening a backup and putting it in place of what is here. */
    Restoring,
}

/** Something that did not work, in one sentence. A restore's problems are said on its sheet, the others on the page. */
internal enum class BackupProblem(val duringRestore: Boolean) {
    CouldNotSave(duringRestore = false),

    /** A device with no picker could not write the backup into Velvet's folder. */
    CouldNotSaveInFolder(duringRestore = false),

    /** There is no app on this device to choose a document with. */
    NoPicker(duringRestore = false),
    NotABackup(duringRestore = true),
    Damaged(duringRestore = true),
    WrongPassphrase(duringRestore = true),
    Newer(duringRestore = true),

    /** The file could not be read, or the device could not take it: nothing changed. */
    CouldNotRestore(duringRestore = true),
}

/**
 * The last backup, as the page says it: [at] ("24 Nov 2026, 22:10"), the file's [name] (may be empty) and its add-ons.
 */
@Immutable internal data class LastBackupLine(val at: String, val name: String, val addons: Int)

/** A backup in Velvet's folder as the list says it: its file's [name] and when it was written ([at]). */
@Immutable internal data class FolderBackupLine(val document: String, val name: String, val at: String)

/** What Velvet's folder holds, as the list of backups to restore shows it once the viewer asked to restore. */
@Immutable
internal sealed interface FolderListing {
    data object Looking : FolderListing

    /** The [backups] there, the one written last first; none, and the viewer is told how to put one there. */
    data class Found(val backups: ImmutableList<FolderBackupLine>) : FolderListing

    /** The folder could not be read. */
    data object Unreadable : FolderListing
}

/**
 * The Backup page. [place] is where this device's backups are (the system's picker, or Velvet's folder where there is
 * none), null until it is known: neither action is offered before. [fileName] is what a new backup is offered to be
 * called ("velvet-backup-2026-11-24.velvet"). [listing] is what Velvet's folder holds, once the viewer asked to restore
 * from it. [restored] is a one-off: a restore is done, and the app goes home with what it brought.
 */
@Immutable
internal data class BackupUiState(
    val last: LastBackupLine? = null,
    val fileName: String = "",
    val task: BackupTask = BackupTask.Idle,
    val problem: BackupProblem? = null,
    val restored: Boolean = false,
    val place: BackupPlace? = null,
    val listing: FolderListing? = null,
) {
    /** The folder's path where this device keeps its backups there, else null (the picker, or not known yet). */
    val folder: String?
        get() = (place as? BackupPlace.Folder)?.path
}

private const val PASSPHRASE_LEAST = 10

/** How far a new passphrase, typed twice, is from being one a backup can be locked with. */
internal enum class PassphraseCheck {
    TooShort,
    TypeAgain,
    Mismatch,
    Ready,
}

/** At least ten characters (as the viewer counts them: an emoji is one), then the same again. Pure. */
internal fun checkPassphrase(first: CharSequence, second: CharSequence): PassphraseCheck =
    when {
        Character.codePointCount(first, 0, first.length) < PASSPHRASE_LEAST -> PassphraseCheck.TooShort
        second.isEmpty() -> PassphraseCheck.TypeAgain
        !first.contentEquals(second) -> PassphraseCheck.Mismatch
        else -> PassphraseCheck.Ready
    }

private val At = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm")
private val Day = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)

/** [last] as the page says it, in [zone] and [locale]'s month names. Pure. */
internal fun lastBackupLine(last: LastBackup, zone: ZoneId, locale: Locale): LastBackupLine =
    LastBackupLine(At.withLocale(locale).withZone(zone).format(last.at), last.name, last.addons)

/** What reading Velvet's folder found, as the list says it, in [zone] and [locale]'s month names. Pure. */
internal fun folderListing(found: Outcome<List<FolderBackup>>, zone: ZoneId, locale: Locale): FolderListing =
    when (found) {
        is Outcome.Failure -> FolderListing.Unreadable
        is Outcome.Success -> {
            val at = At.withLocale(locale).withZone(zone)
            FolderListing.Found(
                found.value.map { FolderBackupLine(it.document, it.name, at.format(it.modified)) }.toImmutableList()
            )
        }
    }

/** What a backup made at [now] is offered to be called: `velvet-backup-2026-11-24.velvet`, the day in [zone]. Pure. */
internal fun backupFileName(now: Instant, zone: ZoneId): String =
    "velvet-backup-${Day.withZone(zone).format(now)}.velvet"

/** Why a restore failed, in the page's terms. */
internal fun DomainError.restoreProblem(): BackupProblem =
    when ((this as? DomainError.Backup)?.fault) {
        BackupFault.NotABackup -> BackupProblem.NotABackup
        BackupFault.Damaged -> BackupProblem.Damaged
        BackupFault.WrongPassphrase -> BackupProblem.WrongPassphrase
        BackupFault.Newer -> BackupProblem.Newer
        null -> BackupProblem.CouldNotRestore
    }
