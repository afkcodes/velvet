package codes.afk.velvet.core.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** A screen's stack of rows: which one has focus, and the scroll that keeps it at the top. */
@Stable
public class TvRowsState internal constructor(internal val list: LazyListState) {
    /** The row that has focus, or the last one that had it. */
    public var focusedRow: Int by mutableIntStateOf(0)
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
}

@Composable
public fun rememberTvRowsState(): TvRowsState {
    val list = rememberLazyListState()
    return remember(list) { TvRowsState(list) }
}
