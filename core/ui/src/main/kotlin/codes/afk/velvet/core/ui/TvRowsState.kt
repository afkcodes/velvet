package codes.afk.velvet.core.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * A screen's stack of rows: which one has focus, whether the viewer is in the rows or on the hero above them, and the
 * scroll that pins the focused row. It is saved with the screen, so a screen built again (coming back from a title's
 * page) stands exactly as it was left.
 */
@Stable
public class TvRowsState
internal constructor(internal val list: LazyListState, focusedRow: Int = 0, isBrowsing: Boolean = false) {
    /** The row that has focus, or the last one that had it. */
    public var focusedRow: Int by mutableIntStateOf(focusedRow)
        internal set

    /**
     * Whether the viewer is browsing the rows: from when focus enters them until it goes to the hero above them
     * ([rest]). The focused row then stands high enough to show whole; at rest the first row peeks under the hero.
     */
    public var isBrowsing: Boolean by mutableStateOf(isBrowsing)
        private set

    /** The item pinned to the top of the stack: the room above the first row at rest, else the focused row. */
    internal val pinnedItem: Int
        get() = if (isBrowsing) itemOf(focusedRow) else REST_ITEM

    /**
     * Brings row [index] into view without animation, so focus can be restored to a card in a row not yet on screen.
     */
    public suspend fun scrollToRow(index: Int) {
        list.scrollToItem(itemOf(index))
        focusedRow = index
        isBrowsing = true
    }

    /** Focus has entered the rows. */
    internal fun browse() {
        isBrowsing = true
    }

    /** Focus has gone to the hero above the rows: the first row goes back to peeking under it. */
    public fun rest() {
        isBrowsing = false
    }

    /** Whether focus is anywhere below the first row, where Back should first return to the top. */
    public val isBelowFirstRow: Boolean
        get() = focusedRow > 0

    internal companion object {
        /** The stack's first item is the room above the first row at rest; the rows follow it. */
        const val REST_ITEM: Int = 0

        fun itemOf(row: Int): Int = row + 1

        // Where each value is in the saved list.
        private const val ROW = 0
        private const val BROWSING = 1
        private const val ITEM = 2
        private const val OFFSET = 3

        val Saver: Saver<TvRowsState, Any> =
            listSaver(
                save = {
                    listOf(
                        it.focusedRow,
                        if (it.isBrowsing) 1 else 0,
                        it.list.firstVisibleItemIndex,
                        it.list.firstVisibleItemScrollOffset,
                    )
                },
                restore = { TvRowsState(LazyListState(it[ITEM], it[OFFSET]), it[ROW], it[BROWSING] == 1) },
            )
    }
}

@Composable
public fun rememberTvRowsState(): TvRowsState =
    rememberSaveable(saver = TvRowsState.Saver) { TvRowsState(LazyListState()) }
