package codes.afk.velvet.core.datastore

import androidx.datastore.core.DataStore
import codes.afk.velvet.core.model.Transport
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

// The download speed the device usually sustains over each kind of network: plain JSON like the other choices (see
// PlainStores.kt), in its own file. Kinds of network only, never a network's name: knowing it would take a permission.

/** The usual sustained speed per kind of network, in bits per second. */
public interface ConnectionSpeedStore {
    /** The speeds; empty until one is measured, or when the stored file could not be read. */
    public val speeds: Flow<Map<Transport, Long>>

    /** Replaces the speeds with what [transform] makes of the current ones. Throws [java.io.IOException]. */
    public suspend fun update(transform: (Map<Transport, Long>) -> Map<Transport, Long>)
}

@Serializable internal data class StoredConnectionSpeeds(val bitsPerSecond: Map<String, Long> = emptyMap())

internal fun StoredConnectionSpeeds.toModel(): Map<Transport, Long> =
    bitsPerSecond
        .mapNotNull { (name, speed) -> Transport.entries.firstOrNull { it.name == name }?.let { it to speed } }
        .toMap()

internal fun Map<Transport, Long>.toStored(): StoredConnectionSpeeds =
    StoredConnectionSpeeds(entries.associate { (transport, speed) -> transport.name to speed })

internal class DataStoreConnectionSpeedStore(private val store: DataStore<StoredConnectionSpeeds>) :
    ConnectionSpeedStore {
    override val speeds: Flow<Map<Transport, Long>> = store.data.map { it.toModel() }

    override suspend fun update(transform: (Map<Transport, Long>) -> Map<Transport, Long>) {
        store.updateData { transform(it.toModel()).toStored() }
    }
}

internal fun connectionSpeedStore(
    produceFile: () -> File,
    scope: CoroutineScope,
    onReset: () -> Unit,
): ConnectionSpeedStore =
    DataStoreConnectionSpeedStore(
        plainDataStore(produceFile, StoredConnectionSpeeds.serializer(), StoredConnectionSpeeds(), scope, onReset)
    )
