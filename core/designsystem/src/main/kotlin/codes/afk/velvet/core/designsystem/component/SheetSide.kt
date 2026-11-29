package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass

/**
 * The sheet as a panel at the window's end ([SheetPlacement.Side]): frost the window's whole height, rounded where it
 * meets the window (its other corners stand past the edge), [SheetWidth.Side] wide inside the system's bars and the
 * camera's cutout on its side and at its top, which its glass reaches under. It comes in from the edge as the sheet
 * rises, on the same springs, its place read in a layer's block, so nothing recomposes as it moves; its glass redraws
 * as it moves over what it frosts, and what stands on the glass is a picture of its own, drawn again only when it
 * changes.
 *
 * Its head stays at its top; its body fills the rest, a list in it scrolling under the head and ending with
 * [sheetFoot], so its last row comes to rest clear of the window's foot.
 */
@Composable
internal fun SideSurface(
    state: SheetState,
    content: SheetContent,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    // Towards the end: right, or left in a window laid out right to left (an offset follows the layout's direction, a
    // layer's translation does not).
    val outwards = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val pastEdge = with(LocalDensity.current) { SheetDims.Radius.toPx() }
    // What the panel covers is the state's to tell (`endCoverPx`), and nothing once it is gone.
    DisposableEffect(state) { onDispose { state.sideWidthPx = 0f } }
    Column(
        modifier
            .fillMaxHeight()
            .onSizeChanged {
                state.sideWidthPx = it.width.toFloat()
                state.sidePastEdgePx = pastEdge
            }
            .offset(x = SheetDims.Radius)
            .graphicsLayer { translationX = (1f - state.progress.value) * size.width * outwards }
            .frostGlass(backdrop, SheetDims.Radius, tracks = { state.progress.value }, style = state.glass)
            // What is on the glass, kept as a picture of its own: the film's copy under the glass changes twelve times
            // a second, and the rows are laid back as that one picture rather than drawn again.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .windowInsetsPadding(SheetInsets.only(WindowInsetsSides.Top + WindowInsetsSides.End))
            .padding(end = SheetDims.Radius)
            .width(SheetWidth.Side)
            .padding(top = SheetDims.PaddingTop)
            .testTag("sheet")
    ) {
        SheetContentColumn(state, content, fill = true)
    }
}
