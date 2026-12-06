package codes.afk.velvet.feature.settings

import codes.afk.velvet.core.model.BackupPlace
import codes.afk.velvet.core.testing.FAKE_BACKUP_FOLDER
import codes.afk.velvet.feature.settings.backup.BackupActions
import codes.afk.velvet.feature.settings.backup.BackupProblem
import codes.afk.velvet.feature.settings.backup.BackupTask
import codes.afk.velvet.feature.settings.backup.BackupUiState
import codes.afk.velvet.feature.settings.backup.FolderBackupLine
import codes.afk.velvet.feature.settings.backup.FolderListing
import codes.afk.velvet.feature.settings.backup.LastBackupLine
import kotlinx.collections.immutable.persistentListOf

internal const val TARGET = "content://com.example.documents/document/new.velvet"
internal const val SOURCE = "content://com.example.documents/document/old.velvet"
internal const val IN_FOLDER = "file://$FAKE_BACKUP_FOLDER/velvet-backup-2026-12-06.velvet"
internal const val PASSPHRASE = "correct horse battery"

/** The Backup page in every state it draws: the mock's numbers, made-up files. */
internal object BackupSamples {
    /** A phone: the system's picker chooses each file. */
    val made =
        BackupUiState(
            last = LastBackupLine("24 Nov 2026, 22:10", "velvet-backup-2026-11-24.velvet", addons = 2),
            fileName = "velvet-backup-2026-11-24.velvet",
            place = BackupPlace.Picker,
        )
    val none = made.copy(last = null)
    val saving = made.copy(task = BackupTask.Saving)
    val couldNotSave = made.copy(problem = BackupProblem.CouldNotSave)

    /** Before the page knows where backups are. */
    val placeUnknown = made.copy(place = null)

    /** A TV with no picker: backups are kept in Velvet's folder. */
    val inFolder = none.copy(place = BackupPlace.Folder(FAKE_BACKUP_FOLDER))
    val inFolderMade = made.copy(place = BackupPlace.Folder(FAKE_BACKUP_FOLDER))
    val folderLooking = inFolder.copy(listing = FolderListing.Looking)
    val folderEmpty = inFolder.copy(listing = FolderListing.Found(persistentListOf()))
    val folderUnreadable = inFolder.copy(listing = FolderListing.Unreadable)
    val folderFound =
        inFolder.copy(
            listing =
                FolderListing.Found(
                    persistentListOf(
                        FolderBackupLine(IN_FOLDER, "velvet-backup-2026-12-06.velvet", "6 Dec 2026, 14:10"),
                        FolderBackupLine("$IN_FOLDER.old", "velvet-backup-2026-11-24.velvet", "24 Nov 2026, 22:10"),
                    )
                )
        )
}

/** Records what the page asked for; a picker answers at once with [TARGET] or [SOURCE], or not at all. */
internal class RecordingBackupActions : BackupActions {
    val calls = mutableListOf<String>()
    var pickerAnswers = true

    override fun onChooseTarget(name: String, onChosen: (String) -> Unit) {
        calls += "target:$name"
        if (pickerAnswers) onChosen(TARGET)
    }

    override fun onChooseSource(onChosen: (String) -> Unit) {
        calls += "source"
        if (pickerAnswers) onChosen(SOURCE)
    }

    override fun onSave(target: String, passphrase: CharArray) {
        calls += "save:$target:${passphrase.concatToString()}"
    }

    override fun onSaveInFolder(passphrase: CharArray) {
        calls += "saveInFolder:${passphrase.concatToString()}"
    }

    override fun onListFolder() {
        calls += "listFolder"
    }

    override fun onRestore(source: String, passphrase: CharArray) {
        calls += "restore:$source:${passphrase.concatToString()}"
    }

    override fun onProblemShown() {
        calls += "problemShown"
    }

    override fun onRestored() {
        calls += "restored"
    }

    override fun onBack() {
        calls += "back"
    }
}
