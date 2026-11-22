package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.focus.CardPlace
import codes.afk.velvet.core.designsystem.focus.FocusStyle
import codes.afk.velvet.core.designsystem.focus.LocalCardPlace
import codes.afk.velvet.core.designsystem.focus.LocalSpotlight
import codes.afk.velvet.core.designsystem.focus.RowFocus
import codes.afk.velvet.core.designsystem.focus.RowScroller
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** The gap between cards of a row, from the prototype (28 px at 1080p). */
private val CardGap = 14.dp

/** A row scrolls only by focus: whatever a focused card asks of its scroll container is answered with no movement. */
@OptIn(ExperimentalFoundationApi::class)
private val NoBringIntoView =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
    }

/**
 * A row of [count] cards on TV, with an optional [heading] above it. [card] draws the card at an index, with a
 * `TvCard`; it never says where the card is in the row or which focus style is active.
 *
 * The row scrolls on its own: the focused card is pinned to the left edge as focus moves (as far as the end of the row
 * allows), in one glide of the standard curve, and Loupe opens room around the focused card in the same motion. The row
 * remembers where focus was ([focusRestorer]), and [focusRequester] lets the screen move focus into it. Every card has
 * a [key] (so focus survives a refresh) and the row is as wide as its parent, with [edgePadding] before the first card,
 * because it must not clip: it leaves `FocusStyle.reach` of room above and below, and draws light into it.
 */
@Composable
public fun TvCardRow(
    count: Int,
    key: (index: Int) -> Any,
    modifier: Modifier = Modifier,
    kind: CardKind = CardKind.Poster,
    focusRequester: FocusRequester? = null,
    edgePadding: Dp = VelvetSpacing.tvEdge,
    heading: (@Composable () -> Unit)? = null,
    card: @Composable (index: Int) -> Unit,
) {
    val style = VelvetTheme.focusStyle
    val state = rememberLazyListState()
    val extent = with(LocalDensity.current) { (kind.tvWidth + CardGap).toPx() }
    val spotlight = LocalSpotlight.current
    val row = remember(state, extent, spotlight) { RowFocus(RowScroller(state, extent), spotlight) }
    LaunchedEffect(row) { row.follow() }
    Column(modifier) {
        heading?.invoke()
        CompositionLocalProvider(LocalBringIntoViewSpec provides NoBringIntoView) {
            LazyRow(
                modifier =
                    Modifier.withFocusRequester(focusRequester).focusRestorer().keepRoomBeyondBounds(style, kind),
                state = state,
                contentPadding = rowPadding(style, edgePadding),
                horizontalArrangement = Arrangement.spacedBy(CardGap),
            ) {
                items(count, key = key, contentType = { kind }) { index ->
                    val place = remember(row, index) { CardPlace(row, index) }
                    CompositionLocalProvider(LocalCardPlace provides place) { card(index) }
                }
            }
        }
    }
}

private fun Modifier.withFocusRequester(requester: FocusRequester?): Modifier =
    if (requester == null) this else focusRequester(requester)

/** A lazy row clips to its bounds, so the room for light is padding inside them. */
private fun rowPadding(style: FocusStyle, edge: Dp): PaddingValues =
    PaddingValues(
        start = edge,
        end = edge + style.displacement(Float.MAX_VALUE),
        top = style.reach,
        bottom = style.reach,
    )

/**
 * The room for light is padding inside the row's bounds, but the layout only needs the heading's gap above the scaled
 * card, so the bounds reach beyond what the row reports to its parent.
 */
private fun Modifier.keepRoomBeyondBounds(style: FocusStyle, kind: CardKind): Modifier =
    layout { measurable, constraints ->
        val growth = (kind.tvWidth / kind.aspectRatio) * (style.peakGrowth * kind.focusGain / 2f)
        val spare = (style.reach - VelvetSpacing.tvRowHeadingGap - growth).roundToPx()
        // The row is measured with the room it will not report as its own, or a parent's limit would cut its padding.
        val placeable = measurable.measure(constraints.offset(vertical = 2 * spare))
        layout(placeable.width, placeable.height - 2 * spare) { placeable.place(0, -spare) }
    }
