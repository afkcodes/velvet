package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.datastore.HostConnectionsStore
import codes.afk.velvet.core.model.HostConnections
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** How many hosts' connections are kept on the device; the one stored longest ago goes first. */
internal const val HOST_CONNECTIONS_KEPT = 100

private const val TAG = "HostConnections"

/**
 * How many connections at once each host served the media fastest (parallel downloading), kept on the device between
 * runs: the player's read-ahead asks before it measures a host, and tells what it measured. Hosts only, never links.
 */
public interface HostConnectionsRepository {
    /** What was last learned of [host]; null when it never was, or when it can't be read. Never throws. */
    public suspend fun remembered(host: String): HostConnections?

    /** Keeps [learned] as what [host] serves best. A failure to keep it is logged, never thrown. */
    public suspend fun remember(host: String, learned: HostConnections)
}

internal class DefaultHostConnectionsRepository
@Inject
constructor(private val store: HostConnectionsStore, private val logger: Logger) : HostConnectionsRepository {
    override suspend fun remembered(host: String): HostConnections? =
        try {
            store.hosts.first()[host]
        } catch (e: IOException) {
            logger.warn(TAG, "Could not read what hosts serve best: ${e.javaClass.simpleName}")
            null
        }

    override suspend fun remember(host: String, learned: HostConnections) {
        try {
            store.update { hosts ->
                val newest = hosts - host + (host to learned)
                newest.entries.drop((newest.size - HOST_CONNECTIONS_KEPT).coerceAtLeast(0)).associate {
                    it.key to it.value
                }
            }
        } catch (e: IOException) {
            logger.warn(TAG, "Could not keep what a host serves best: ${e.javaClass.simpleName}")
        }
    }
}
