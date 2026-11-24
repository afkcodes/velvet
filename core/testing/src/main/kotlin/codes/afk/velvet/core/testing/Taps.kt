package codes.afk.velvet.core.testing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Taps [outside] past [edge] of [node]'s drawn bounds, level with its middle, on the root: what a thumb that lands just
 * beside a small control does. Bounds say where a control is drawn, not where it answers: a clip above it can take the
 * touch without a word, so a touch target is proved by a tap, not by a measurement.
 */
public fun ComposeContentTestRule.tapBeyond(node: SemanticsNodeInteraction, edge: Edge, outside: Dp) {
    val bounds = node.getBoundsInRoot()
    val middleX = (bounds.left + bounds.right) / 2
    val middleY = (bounds.top + bounds.bottom) / 2
    val (x, y) =
        when (edge) {
            Edge.Left -> bounds.left - outside to middleY
            Edge.Right -> bounds.right + outside to middleY
            Edge.Top -> middleX to bounds.top - outside
            Edge.Bottom -> middleX to bounds.bottom + outside
        }
    tapAt(x, y)
}

/** Taps the outermost root (a window's insets override composes a second one inside it) at ([x], [y]) dp. */
public fun ComposeContentTestRule.tapAt(x: Dp, y: Dp) {
    val at = with(density) { Offset(x.toPx(), y.toPx()) }
    onAllNodes(isRoot()).onFirst().performTouchInput { click(at) }
    waitForIdle()
}

/** The least square a finger is given: what a control drawn smaller must still answer in. */
private val Finger = 48.dp

/**
 * Taps just inside the edge of the 48 dp square centred on [node], past [edge] of what it draws (1 dp inside it, or 0.5
 * dp past the drawing where it is drawn 46 or more across): the farthest a thumb can land and still be answered. Only
 * for a control shorter than 48 dp along that axis; a wider one has no such square.
 */
public fun ComposeContentTestRule.tapJustInsideTheTarget(node: SemanticsNodeInteraction, edge: Edge) {
    val bounds = node.getBoundsInRoot()
    val along = if (edge == Edge.Left || edge == Edge.Right) bounds.right - bounds.left else bounds.bottom - bounds.top
    tapBeyond(node, edge, maxOf((Finger - along) / 2 - 1.dp, 0.5.dp))
}
