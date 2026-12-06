package codes.afk.velvet.core.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * A screen's stack of rows: which one has focus, and the scroll that keeps it at the top. It is saved with the screen,
 * so a screen built again (coming back from a title's page) stands exactly as it was left.
 */
@Stable
public class TvRowsState internal constructor(internal val list: LazyListState, focusedRow: Int = 0) {
    /** The row that has focus, or the last one that had it. */
    public var focusedRow: Int by mutableIntStateOf(focusedRow)
        internal set

    /**
     * Brings row [index] into view without animation, so focus can be restored to a card in a row not yet on screen.
     */
    public suspend fun scrollToRow(index: Int) {
        list.scrollToItem(index)
        focusedRow = index
    }

    /** Whether focus is anywhere below the first row, where Back should first return to the top. */
    public val isBelowFirstRow: Boolean
        get() = focusedRow > 0

    internal companion object {
        // Where each value is in the saved list.
        private const val ROW = 0
        private const val ITEM = 1
        private const val OFFSET = 2

        val Saver: Saver<TvRowsState, Any> =
            listSaver(
                save = { listOf(it.focusedRow, it.list.firstVisibleItemIndex, it.list.firstVisibleItemScrollOffset) },
                restore = { TvRowsState(LazyListState(it[ITEM], it[OFFSET]), it[ROW]) },
            )
    }
}

@Composable
public fun rememberTvRowsState(): TvRowsState =
    rememberSaveable(saver = TvRowsState.Saver) { TvRowsState(LazyListState()) }
