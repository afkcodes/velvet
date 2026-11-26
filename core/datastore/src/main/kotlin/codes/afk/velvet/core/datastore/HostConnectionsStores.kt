package codes.afk.velvet.core.datastore

import androidx.datastore.core.DataStore
import codes.afk.velvet.core.model.HostConnections
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

// How many connections at once each host served fastest (parallel downloading): plain JSON like the other choices
// (see PlainStores.kt), in its own file. Keyed by a stream link's host alone, never the link: its path and query carry
// tokens. About this device's connection, so never in a backup.

/** What was learned of each host's connections, by host. */
public interface HostConnectionsStore {
    /** The hosts; empty until one is measured, or when the stored file could not be read. */
    public val hosts: Flow<Map<String, HostConnections>>

    /** Replaces the hosts with what [transform] makes of the current ones. Throws [java.io.IOException]. */
    public suspend fun update(transform: (Map<String, HostConnections>) -> Map<String, HostConnections>)
}

@Serializable internal data class StoredHostConnections(val connections: Int, val measuredAt: Long)

@Serializable internal data class StoredHostConnectionsFile(val hosts: Map<String, StoredHostConnections> = emptyMap())

internal fun StoredHostConnectionsFile.toModel(): Map<String, HostConnections> = hosts.mapValues { (_, it) ->
    HostConnections(it.connections, Instant.ofEpochMilli(it.measuredAt))
}

internal fun Map<String, HostConnections>.toStored() =
    StoredHostConnectionsFile(
        mapValues { (_, it) -> StoredHostConnections(it.connections, it.measuredAt.toEpochMilli()) }
    )

internal class DataStoreHostConnectionsStore(private val store: DataStore<StoredHostConnectionsFile>) :
    HostConnectionsStore {
    override val hosts: Flow<Map<String, HostConnections>> = store.data.map { it.toModel() }

    override suspend fun update(transform: (Map<String, HostConnections>) -> Map<String, HostConnections>) {
        store.updateData { transform(it.toModel()).toStored() }
    }
}

internal fun hostConnectionsStore(
    produceFile: () -> File,
    scope: CoroutineScope,
    onReset: () -> Unit,
): HostConnectionsStore =
    DataStoreHostConnectionsStore(
        plainDataStore(produceFile, StoredHostConnectionsFile.serializer(), StoredHostConnectionsFile(), scope, onReset)
    )
