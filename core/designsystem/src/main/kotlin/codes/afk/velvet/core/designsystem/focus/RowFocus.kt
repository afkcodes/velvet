package codes.afk.velvet.core.designsystem.focus

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.util.lerp
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private const val NONE = -1

/** Below this, a row is so nearly out of focus that the loupe may jump to where focus arrives instead of sliding. */
private const val SNAP_PRESENCE = 0.02f

/** A card's place in its row, which `TvCardRow` provides to every card it holds. */
internal class CardPlace(val row: RowFocus, val index: Int)

/** Null for a card that is not in a row (a grid cell, a lone card). */
internal val LocalCardPlace = compositionLocalOf<CardPlace?> { null }

/**
 * Scrolls a row of equally wide cards: [extent] pixels from one card's start to the next card's start. A focused card
 * is pinned to the row's start, unless the row's end gets there first.
 */
internal class RowScroller(private val state: LazyListState, val extent: Float) {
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

    /** Whether card [index] can sit at the row's start. */
    fun canPin(index: Int): Boolean = index * extent <= maxOffset()

    /** Scrolls by [delta] pixels right away, and returns how many the list took. */
    fun scrollBy(delta: Float): Float = state.dispatchRawDelta(delta)
}

/**
 * Where focus is in one row, as numbers that animate together. Each press of a D-pad key glides all of them from where
 * they are to where they must be, on one curve, so the cards and the scroll can neither overshoot nor reverse:
 *
 * - [position]: the focused card's place in the row, fractional while focus moves (a loupe sliding along the row).
 * - [presence]: 1 while the row has focus, 0 when it has not.
 * - [pin]: 1 when the focused card is pinned to the row's start, 0 when the end of the row stops it.
 * - [dim]: 1 while some card on the screen has focus, so the row steps back.
 * - [scrollOffset]: how far the row is scrolled, so a style can tell whether room it opens would cross the row's edge.
 *
 * Cards read these in draw and layout lambdas only. The row's scroll is driven by the same glide.
 */
@Stable
internal class RowFocus(private val scroller: RowScroller, private val spotlight: Spotlight) {
    var position by mutableFloatStateOf(0f)
        private set

    var presence by mutableFloatStateOf(0f)
        private set

    var pin by mutableFloatStateOf(0f)
        private set

    var dim by mutableFloatStateOf(0f)
        private set

    /** How far apart the starts of two neighbouring cards are, in pixels. */
    val extent: Float
        get() = scroller.extent

    /** How far the row is scrolled, in pixels, as the last glide left it. */
    var scrollOffset by mutableFloatStateOf(0f)
        private set

    private var focusedIndex by mutableIntStateOf(NONE)

    /** Whether card [index] can be pinned to the row's start, for the card that is about to be focused. */
    fun pinnedAt(index: Int): Boolean = scroller.canPin(index)

    /** A card says whether it has focus. A card losing focus after another gained it changes nothing. */
    fun report(index: Int, focused: Boolean) {
        if (focused) focusedIndex = index else if (focusedIndex == index) focusedIndex = NONE
    }

    /** Glides to wherever focus goes, until cancelled. */
    suspend fun follow() = coroutineScope {
        launch { snapshotFlow { spotlight.isLit }.collectLatest { glideDim(if (it) 1f else 0f) } }
        launch { snapshotFlow { focusedIndex }.collectLatest { glideTo(it) } }
    }

    private suspend fun glideDim(target: Float) {
        animate(dim, target, animationSpec = tween(VelvetMotion.DimMillis, easing = CssEase)) { value, _ ->
            dim = value
        }
    }

    private suspend fun glideTo(index: Int) {
        if (index == NONE) glideOut() else glideIn(index)
    }

    /** Focus left the row: the loupe fades where it is, and the row stays scrolled as it is. */
    private suspend fun glideOut() {
        if (presence == 0f) return
        glide(
            fromPosition = position,
            toPosition = position,
            toPresence = 0f,
            toPin = pin,
            toScroll = scroller.offset(),
        )
    }

    /**
     * Focus arrived at card [index]: the loupe slides to it (or opens there, if the row had none), and it is pinned.
     */
    private suspend fun glideIn(index: Int) {
        glide(
            fromPosition = if (presence < SNAP_PRESENCE) index.toFloat() else position,
            toPosition = index.toFloat(),
            toPresence = 1f,
            toPin = if (scroller.canPin(index)) 1f else 0f,
            toScroll = scroller.pinnedOffset(index),
        )
    }

    private suspend fun glide(
        fromPosition: Float,
        toPosition: Float,
        toPresence: Float,
        toPin: Float,
        toScroll: Float,
    ) {
        val fromPresence = presence
        val fromPin = pin
        val fromScroll = scroller.offset()
        var scrolled = fromScroll
        scrollOffset = fromScroll
        position = fromPosition
        animate(0f, 1f, animationSpec = tween(VelvetMotion.ScrollMillis, easing = VelvetMotion.standardEasing)) { e, _
            ->
            position = lerp(fromPosition, toPosition, e)
            presence = lerp(fromPresence, toPresence, e)
            pin = lerp(fromPin, toPin, e)
            scrolled += scroller.scrollBy(lerp(fromScroll, toScroll, e) - scrolled)
            scrollOffset = scrolled
        }
    }
}
