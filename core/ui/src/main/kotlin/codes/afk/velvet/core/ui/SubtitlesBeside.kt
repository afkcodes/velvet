package codes.afk.velvet.core.ui

import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt

/**
 * A panel over the end of the picture the subtitles stand on (the player's menus in landscape), for the subtitles to
 * keep beside it. [restPx] is read while composing and measuring, [shown] while placing and drawing.
 */
@Stable
public interface PanelAtEnd {
    /** How much of the end it covers when it stands at rest, in pixels: 0 while there is none. */
    public val restPx: Float

    /** How far in it stands now, from 0 (away) to 1 (at rest), as its edge moves. */
    public val shown: Float
}

/** Which of the two settled layouts of the subtitles a block is. */
internal enum class Settled {
    /** As the whole picture holds them, with no panel. */
    Whole,

    /** As the picture beside the panel at rest holds them. */
    Beside,
}

/**
 * Lays the subtitles out as [settled] says, at that width and no other, so their lines break only as they do with the
 * panel away or at rest, never at a width between; and places and fades them as the panel stands now (read while
 * placing and drawing, so its slide recomposes and measures nothing): centred in what of the picture shows beside it,
 * the whole layout fading out as the panel comes in ([PanelAtEnd.shown]) and the one beside it fading in.
 */
internal fun Modifier.settledBeside(panel: PanelAtEnd?, settled: Settled): Modifier {
    if (panel == null) return this
    return layout { measurable, constraints ->
        val whole = constraints.maxWidth
        val rest = panel.restPx.roundToInt().coerceIn(0, whole)
        val width = if (settled == Settled.Beside) whole - rest else whole
        val placeable =
            measurable.measure(constraints.copy(minWidth = minOf(constraints.minWidth, width), maxWidth = width))
        layout(whole, placeable.height) {
            val cover = rest * panel.shown.coerceIn(0f, 1f)
            val centre = (whole - cover) / 2f
            placeable.placeRelative((centre - placeable.width / 2f).roundToInt(), 0)
        }
    }
        .graphicsLayer {
            val shown = panel.shown.coerceIn(0f, 1f)
            alpha = if (settled == Settled.Beside) shown else 1f - shown
        }
}
