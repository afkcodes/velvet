package codes.afk.velvet.core.datastore

import androidx.datastore.core.DataStore
import codes.afk.velvet.core.model.LastBackup
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

// When the last backup was made, and what it was called: plain JSON like the other choices (see PlainStores.kt). It
// is about this device, so a restore leaves it alone.

/** The last backup made on this device, for the Backup page to say. */
public interface LastBackupStore {
    /** The last backup; null while none was made, or when the stored file could not be read. */
    public val last: Flow<LastBackup?>

    /** Remembers [backup] as the last one. Throws [java.io.IOException] when the file can't be written. */
    public suspend fun set(backup: LastBackup)
}

@Serializable internal data class StoredLastBackup(val at: Long, val name: String = "", val addons: Int = 0)

@Serializable internal data class StoredLastBackupFile(val last: StoredLastBackup? = null)

internal class DataStoreLastBackupStore(private val store: DataStore<StoredLastBackupFile>) : LastBackupStore {
    override val last: Flow<LastBackup?> =
        store.data.map { file -> file.last?.let { LastBackup(Instant.ofEpochMilli(it.at), it.name, it.addons) } }

    override suspend fun set(backup: LastBackup) {
        store.updateData {
            StoredLastBackupFile(StoredLastBackup(backup.at.toEpochMilli(), backup.name, backup.addons))
        }
    }
}

internal fun lastBackupStore(produceFile: () -> File, scope: CoroutineScope, onReset: () -> Unit): LastBackupStore =
    DataStoreLastBackupStore(
        plainDataStore(produceFile, StoredLastBackupFile.serializer(), StoredLastBackupFile(), scope, onReset)
    )
