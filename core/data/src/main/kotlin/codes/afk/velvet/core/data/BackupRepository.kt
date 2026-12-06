package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.flatMap
import codes.afk.velvet.core.data.backup.BackupData
import codes.afk.velvet.core.data.backup.BackupFile
import codes.afk.velvet.core.data.backup.DeviceBackup
import codes.afk.velvet.core.datastore.LastBackupStore
import codes.afk.velvet.core.model.BackupPlace
import codes.afk.velvet.core.model.FolderBackup
import codes.afk.velvet.core.model.LastBackup
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

private const val TAG = "Backup"

/**
 * A backup of Velvet in one file, locked with a passphrase (ADR 0017): the add-ons with their links, the preferences,
 * the player's choices, the recent searches, the watchlist and the watch progress. It moves Velvet to another phone, or
 * across an install that had to start empty. Files are named by the content URI the system's document picker gave, or,
 * on a device with no picker (a TV), by the `file://` URI of a file in Velvet's own folder ([place]); both are read and
 * written the same way.
 */
public interface BackupRepository {
    /** The last backup made on this device, or null when none was. Follows changes. */
    public val last: Flow<LastBackup?>

    /**
     * Where backups are on this device: chosen with the system's document picker, or, where there is none (a TV, or
     * only a stub for one), kept in Velvet's own folder on shared storage. Asked of the system each time; main-safe.
     */
    public suspend fun place(): BackupPlace

    /**
     * The backups in Velvet's folder ([BackupPlace.Folder]), the one written last first, as documents [restore] opens.
     * Fails with [DomainError.Storage] when the folder cannot be read.
     */
    public suspend fun inFolder(): Outcome<List<FolderBackup>>

    /**
     * A new document in Velvet's folder for a backup offered as [name], for [save] to write: that name, or a numbered
     * one when a file is already called that. Fails with [DomainError.Storage] when there is no folder.
     */
    public suspend fun newInFolder(name: String): Outcome<String>

    /**
     * Writes a backup of what is on the device, locked with [passphrase], to the document [target], and remembers it as
     * [last]. [passphrase] is wiped once used. Fails with [DomainError.Storage] when the device or the document cannot
     * be read or written.
     */
    public suspend fun save(target: String, passphrase: CharArray): Outcome<LastBackup>

    /**
     * Replaces the add-ons, preferences, player choices, recent searches, watchlist and progress on this device with
     * the backup in the document [source], opened with [passphrase] (wiped once used). Nothing changes unless the whole
     * backup reads: a wrong passphrase or a damaged file fails with [DomainError.Backup]. Should the device fail to
     * take it, what was there is put back and it fails with [DomainError.Storage]. The restored add-ons' manifests are
     * asked for before it returns, so their catalogs can show at once; an add-on that does not answer comes when it
     * does.
     */
    public suspend fun restore(source: String, passphrase: CharArray): Outcome<Unit>
}

internal class DefaultBackupRepository
@Inject
constructor(
    private val device: DeviceBackup,
    private val file: BackupFile,
    private val lastBackups: LastBackupStore,
    private val addons: AddonRepository,
    private val clock: Clock,
    private val logger: Logger,
) : BackupRepository {
    override val last: Flow<LastBackup?> = lastBackups.last

    override suspend fun place(): BackupPlace = file.places.place()

    override suspend fun inFolder(): Outcome<List<FolderBackup>> = storage { file.places.inFolder() }

    override suspend fun newInFolder(name: String): Outcome<String> = storage { file.places.newInFolder(name) }

    override suspend fun save(target: String, passphrase: CharArray): Outcome<LastBackup> {
        val saved =
            try {
                storage {
                    val data = device.read()
                    val created = clock.instant()
                    val name = file.write(target, data, created, passphrase)
                    LastBackup(created, name.orEmpty(), data.addons.size)
                }
            } finally {
                passphrase.fill(Char.MIN_VALUE)
            }
        if (saved is Outcome.Success) remember(saved.value)
        return saved
    }

    override suspend fun restore(source: String, passphrase: CharArray): Outcome<Unit> {
        val opened =
            try {
                storageOutcome { file.read(source, passphrase) }
            } finally {
                passphrase.fill(Char.MIN_VALUE)
            }
        return opened.flatMap { data -> storageOutcome { replace(data, before = device.read()) } }
    }

    /** The file is written; failing to remember it only costs the Backup page its "Last backup". */
    private suspend fun remember(backup: LastBackup) {
        if (storage { lastBackups.set(backup) } is Outcome.Failure) {
            logger.warn(TAG, "The backup was saved but could not be remembered")
        }
    }

    /** Puts [data] in place of [before]; should the device fail to take it, puts [before] back. */
    private suspend fun replace(data: BackupData, before: BackupData): Outcome<Unit> {
        val written = storage { device.write(data) }
        if (written is Outcome.Failure) {
            val undone = storage { device.write(before) } is Outcome.Success
            logger.warn(TAG, "A restore could not be written; what was there ${if (undone) "is" else "is not"} back")
            return written
        }
        storage { device.forgetDropped(before.addons, data.addons) }
        logger.debug(
            TAG,
            "Restored ${data.addons.size} add-ons, ${data.watchlist.size} saved, ${data.progress.size} played",
        )
        // An add-on is listed once its manifest is cached, and the restored ones' are not: ask for them now.
        addons.refreshManifests(force = true)
        return Outcome.Success(Unit)
    }
}
