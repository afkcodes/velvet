package codes.afk.velvet.core.testing

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.BackupRepository
import codes.afk.velvet.core.model.BackupPlace
import codes.afk.velvet.core.model.FolderBackup
import codes.afk.velvet.core.model.LastBackup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Where [FakeBackupRepository] says a device with no document picker keeps its backups. */
public const val FAKE_BACKUP_FOLDER: String = "/storage/emulated/0/Android/data/codes.afk.velvet/files/backups"

/**
 * A [BackupRepository] that answers what the test sets and records what it was asked: the document and the passphrase
 * as it was given. Like the real one, it wipes the passphrase it was handed.
 */
public class FakeBackupRepository(initial: LastBackup? = null) : BackupRepository {
    private val state = MutableStateFlow(initial)

    override val last: Flow<LastBackup?> = state

    /** What [place] answers: the picker unless the test says the device has none. */
    public var placeAnswer: BackupPlace = BackupPlace.Picker

    /** What [inFolder] answers. */
    public var folderAnswer: Outcome<List<FolderBackup>> = Outcome.Success(emptyList())

    /** While set, [inFolder] waits for it: the test sees what shows while the folder is read. */
    public var folderPause: CompletableDeferred<Unit>? = null

    /** What [newInFolder] answers, given the name; the folder's file of that name by default. */
    public var newInFolderAnswer: (String) -> Outcome<String> = { Outcome.Success("file://$FAKE_BACKUP_FOLDER/$it") }

    /** What [save] answers; a success also becomes [last]. */
    public var saveOutcome: Outcome<LastBackup> =
        Outcome.Success(LastBackup(FixedClock.DEFAULT_START, "velvet-backup-2026-11-22.velvet", addons = 2))

    /** What [restore] answers. */
    public var restoreOutcome: Outcome<Unit> = Outcome.Success(Unit)

    /** While set, [save] and [restore] wait for it: the test sees what shows while they work. */
    public var pause: CompletableDeferred<Unit>? = null

    /** Every [save], as the document and the passphrase. */
    public val saves: MutableList<Pair<String, String>> = mutableListOf()

    /** Every [restore], as the document and the passphrase. */
    public val restores: MutableList<Pair<String, String>> = mutableListOf()

    /** Every name [newInFolder] was asked for. */
    public val newInFolderNames: MutableList<String> = mutableListOf()

    override suspend fun place(): BackupPlace = placeAnswer

    override suspend fun inFolder(): Outcome<List<FolderBackup>> {
        folderPause?.await()
        return folderAnswer
    }

    override suspend fun newInFolder(name: String): Outcome<String> {
        newInFolderNames += name
        return newInFolderAnswer(name)
    }

    override suspend fun save(target: String, passphrase: CharArray): Outcome<LastBackup> {
        saves += target to passphrase.concatToString()
        passphrase.fill(Char.MIN_VALUE)
        pause?.await()
        val outcome = saveOutcome
        if (outcome is Outcome.Success) state.value = outcome.value
        return outcome
    }

    override suspend fun restore(source: String, passphrase: CharArray): Outcome<Unit> {
        restores += source to passphrase.concatToString()
        passphrase.fill(Char.MIN_VALUE)
        pause?.await()
        return restoreOutcome
    }
}
