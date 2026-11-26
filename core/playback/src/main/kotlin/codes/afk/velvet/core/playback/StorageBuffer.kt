package codes.afk.velvet.core.playback

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The storage buffer as Settings shows it: what the films played lately keep on the device, so a slow connection, a
 * short drop or a rewind doesn't stall playback. The player fills it ahead of where it plays; Settings sets its budget
 * ([StorageBudget]) and empties it.
 */
public interface StorageBuffer {
    /** How much it holds and whether a player is open; [refresh] reads the size again. */
    public val state: StateFlow<StorageBufferState>

    /** Reads how much it holds now. Main-safe: the disk work runs on the IO dispatcher. */
    public suspend fun refresh()

    /** Empties it, then reads its size again; does nothing while a player is open ([StorageBufferState.inUse]). */
    public suspend fun clear()
}

/**
 * @property usedBytes what it holds of every film, in bytes; null until it has been read.
 * @property inUse whether a player is open, reading and writing it: it can't be emptied then.
 */
public data class StorageBufferState(val usedBytes: Long? = null, val inUse: Boolean = false)

/** The storage buffer's budget in bytes, as the viewer sets it (Settings › Playback › Buffer on storage). */
public fun interface StorageBudget {
    public fun bytes(): Flow<Long>
}
