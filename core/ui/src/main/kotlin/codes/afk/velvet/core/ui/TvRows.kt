package codes.afk.velvet.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import kotlinx.coroutines.flow.collectLatest

/** The stack scrolls only to pin the focused row, never because a card asks to be brought into view. */
@OptIn(ExperimentalFoundationApi::class)
private val PinRowsOnly =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
    }

/**
 * The stack of [rowCount] rows under a TV screen's hero, from [topInset] down. Focus moving to a row glides it to the
 * top of the stack ([topInset] from the top of the screen) in one step of the standard curve, and the rows above it
 * fade out (as in the prototype), so they never cross the hero text. Up from the first row calls [navRequester] to
 * reach the top navigation; [contentRequester] puts focus back on the card the user left. The stack is as tall as the
 * screen so that the light of a focused card is never clipped; give the rows their own top padding through [topInset].
 *
 * [row] draws row `index`; it is a `TvCardRow` (so it keeps its own place) or any other focusable content.
 */
@Composable
public fun TvRows(
    rowCount: Int,
    rowKey: (Int) -> Any,
    state: TvRowsState,
    topInset: Dp,
    navRequester: FocusRequester,
    contentRequester: FocusRequester,
    modifier: Modifier = Modifier,
    row: @Composable (index: Int) -> Unit,
) {
    LaunchedEffect(state) {
        // Latest: a new target replaces a glide still under way, and a glide cut short by an instant scroll (focus
        // restored to a row) never stops the stack from following focus.
        snapshotFlow { state.focusedRow }.collectLatest { state.list.animateScrollToItem(it) }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides PinRowsOnly) {
        LazyColumn(
            modifier =
                modifier
                    .onPreviewKeyEvent { event ->
                        val up = event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp
                        up && state.focusedRow == 0 && navRequester.requestFocus()
                    }
                    .focusRequester(contentRequester)
                    .focusRestorer(),
            state = state.list,
            contentPadding = PaddingValues(top = topInset),
        ) {
            items(rowCount, key = rowKey, contentType = { ROW_CONTENT_TYPE }) { index ->
                FocusTracked(index, state) { row(index) }
            }
        }
    }
}

private const val ROW_CONTENT_TYPE = "row"
private const val PAST_ROW_ALPHA = 0f

/** Tells [state] when focus enters row [index], and fades the row out while focus is on a later one. */
@Composable
private fun FocusTracked(index: Int, state: TvRowsState, content: @Composable () -> Unit) {
    val past by remember(index, state) { derivedStateOf { index < state.focusedRow } }
    val alpha =
        animateFloatAsState(
            targetValue = if (past) PAST_ROW_ALPHA else 1f,
            animationSpec = tween(VelvetMotion.DimMillis, easing = VelvetMotion.standardEasing),
            label = "pastRow",
        )
    Box(
        Modifier.onFocusChanged { if (it.hasFocus) state.focusedRow = index }.graphicsLayer { this.alpha = alpha.value }
    ) {
        content()
    }
}
