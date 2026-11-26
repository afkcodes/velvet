package codes.afk.velvet.core.testing

import codes.afk.velvet.core.playback.StorageBuffer
import codes.afk.velvet.core.playback.StorageBufferState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * A [StorageBuffer] that holds [heldBytes] until it is cleared: a test sets what it holds and whether a player is open
 * ([inUse]); [refresh] reports the size, and [clear] empties it unless a player is open, as the real one does.
 */
public class FakeStorageBuffer(public var heldBytes: Long = 0, inUse: Boolean = false) : StorageBuffer {
    private val mutableState = MutableStateFlow(StorageBufferState(inUse = inUse))

    /** How many times it was asked to clear. */
    public var clears: Int = 0
        private set

    override val state: StateFlow<StorageBufferState> = mutableState

    /** A player opens (true) or closes (false). */
    public fun inUse(open: Boolean) {
        mutableState.update { it.copy(inUse = open) }
    }

    override suspend fun refresh() {
        mutableState.update { it.copy(usedBytes = heldBytes) }
    }

    override suspend fun clear() {
        clears++
        if (!mutableState.value.inUse) heldBytes = 0
        refresh()
    }
}
