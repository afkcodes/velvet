package codes.afk.velvet.core.designsystem.phone

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntSize

/**
 * Lays what follows it out in at least [MinimumTouchTarget] each way, with the drawing at [alignment] in it, so a
 * control drawn smaller takes a finger across the whole of it. Put it after the click handling ([pressable],
 * [rowPress]) and before the drawing, which it leaves as it was.
 *
 * It is real layout, not a wider area for a touch: what is only a touch's reach loses to anything under it that is hit
 * inside its own edges (the player's touch layer, over the whole film), so the target has to be laid out. Its parent
 * therefore gives the room it takes, out of its own gaps and padding, as #44's top bars do: the drawing stays where it
 * was. A control already 48 dp or more along an axis is not grown along it.
 */
public fun Modifier.touchTarget(alignment: Alignment = Alignment.Center): Modifier = layout { measurable, constraints ->
    val drawn = measurable.measure(constraints.copy(minHeight = 0))
    val target = MinimumTouchTarget.roundToPx()
    val width = maxOf(drawn.width, target).coerceIn(constraints.minWidth, constraints.maxWidth)
    val height = maxOf(drawn.height, target).coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(width, height) {
        val at = alignment.align(IntSize(drawn.width, drawn.height), IntSize(width, height), layoutDirection)
        drawn.place(at)
    }
}
