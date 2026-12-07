package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * The sheet as a panel at the window's end ([SheetPlacement.Side]): the sheet's surface, its corners round, inside the
 * system's bars and the camera's cutout at its top and its end and 8 dp in from them and from the foot,
 * [SheetWidth.Side] wide. It comes in from the edge as the sheet rises, on the same springs, its place read in a
 * layer's block, so nothing recomposes as it moves; what stands on it is clipped to its corners and drawn again only
 * when it changes.
 *
 * Its head stays at its top; its body fills the rest, a list in it scrolling under the head and ending with
 * [sheetFoot], so its last row comes to rest clear of the window's foot.
 */
@Composable
internal fun SideSurface(state: SheetState, content: SheetContent, modifier: Modifier = Modifier) {
    // Towards the end: right, or left in a window laid out right to left (a padding follows the layout's direction, a
    // layer's translation does not).
    val outwards = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val colors = VelvetTheme.colors
    // What the panel covers is the state's to tell (`endCoverPx`), and nothing once it is gone.
    DisposableEffect(state) { onDispose { state.sideWidthPx = 0f } }
    Column(
        modifier
            .fillMaxHeight()
            .onSizeChanged { state.sideWidthPx = it.width.toFloat() }
            .graphicsLayer { translationX = (1f - state.progress.value) * size.width * outwards }
            .windowInsetsPadding(SheetInsets.only(WindowInsetsSides.Top + WindowInsetsSides.End))
            .padding(top = SheetDims.Inset, end = SheetDims.Inset, bottom = SheetDims.Inset)
            .width(SheetWidth.Side)
            .clip(VelvetShapes.lg)
            .sheetSurface(colors)
            .padding(top = SheetDims.PaddingTop)
            .testTag("sheet")
    ) {
        SheetContentColumn(state, content, fill = true)
    }
}
