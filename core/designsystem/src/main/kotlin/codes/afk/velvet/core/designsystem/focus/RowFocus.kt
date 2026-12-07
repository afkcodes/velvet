package codes.afk.velvet.core.designsystem.focus

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.util.lerp
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import kotlinx.coroutines.flow.collectLatest

private const val NONE = -1

/** A card's place in its row, which `TvCardRow` provides to every card it holds. */
internal class CardPlace(val row: RowFocus, val index: Int)

/** Null for a card that is not in a row (a grid cell, a lone card). */
internal val LocalCardPlace = compositionLocalOf<CardPlace?> { null }

/**
 * Scrolls a row of equally wide cards: [extent] pixels from one card's start to the next card's start. A focused card
 * is pinned to the row's start, unless the row's end gets there first.
 */
internal class RowScroller(private val state: LazyListState, private val extent: Float) {
    /** How far the row is scrolled, in pixels. */
    fun offset(): Float = state.firstVisibleItemIndex * extent + state.firstVisibleItemScrollOffset

    /** The furthest the row can scroll; the cards stop sliding when the last one is in view. */
    private fun maxOffset(): Float {
        val info = state.layoutInfo
        val content =
            info.beforeContentPadding + info.totalItemsCount * extent - info.mainAxisItemSpacing +
                info.afterContentPadding
        return (content - info.viewportSize.width).coerceAtLeast(0f)
    }

    /** Where to scroll to so card [index] is pinned at the start, or as near as the end of the row allows. */
    fun pinnedOffset(index: Int): Float = (index * extent).coerceAtMost(maxOffset())

    /** Scrolls by [delta] pixels right away, and returns how many the list took. */
    fun scrollBy(delta: Float): Float = state.dispatchRawDelta(delta)
}

/**
 * Where focus is in one row. Each press of a D-pad key glides the row from where it is to where the focused card is
 * pinned, on one curve, so the scroll can neither overshoot nor reverse; a press during a glide starts the next one from
 * where the row is. Focus leaving the row leaves it where it is.
 */
@Stable
internal class RowFocus(private val scroller: RowScroller) {
    private var focusedIndex by mutableIntStateOf(NONE)

    /** A card says whether it has focus. A card losing focus after another gained it changes nothing. */
    fun report(index: Int, focused: Boolean) {
        if (focused) focusedIndex = index else if (focusedIndex == index) focusedIndex = NONE
    }

    /** Glides to wherever focus goes, until cancelled. */
    suspend fun follow() {
        snapshotFlow { focusedIndex }.collectLatest { if (it != NONE) glideTo(it) }
    }

    private suspend fun glideTo(index: Int) {
        val from = scroller.offset()
        val to = scroller.pinnedOffset(index)
        var scrolled = from
        animate(0f, 1f, animationSpec = tween(VelvetMotion.ScrollMillis, easing = VelvetMotion.standardEasing)) { e, _
            ->
            scrolled += scroller.scrollBy(lerp(from, to, e) - scrolled)
        }
    }
}
