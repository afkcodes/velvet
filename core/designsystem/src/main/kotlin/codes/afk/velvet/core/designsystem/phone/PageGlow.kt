package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors

// `.glow` in `pages.css`: a box 80 dp wider than the page each side, from 140 dp above its top, 420 dp tall, lit by
// `radial-gradient(60% 55% at 50% 30%, glow, transparent 70%)`.
private val BoxOutset = 80.dp
private val BoxTop = (-140).dp
private val BoxHeight = 420.dp
private const val RADIUS_X = .6f
private const val RADIUS_Y = .55f
private const val CENTRE_Y = .3f
private const val CLEAR_AT = .7f

/** The glow is clear past this far down the page, so it is drawn no taller. */
private val GlowDepth = 160.dp

/**
 * The warm light at the top of a browsing page (`.glow`): an ellipse of [VelvetColors.glow] fading to nothing, wider
 * than the screen, its middle just above the top. It belongs to the page and moves with it ([followPage]); a field or a
 * chip of frost on the page reads it as its backdrop. Nothing in it moves or recomposes.
 */
@Composable
public fun PageGlow(modifier: Modifier = Modifier) {
    Spacer(
        modifier
            .fillMaxWidth()
            .height(GlowDepth)
            .clearAndSetSemantics {}
            .drawWithCache {
                val boxWidth = size.width + BoxOutset.toPx() * 2
                val radiusX = boxWidth * RADIUS_X
                val radiusY = BoxHeight.toPx() * RADIUS_Y
                val centre = Offset(size.width / 2f, BoxTop.toPx() + BoxHeight.toPx() * CENTRE_Y)
                // The same colour at nothing at the edge: CSS fades in premultiplied colour, which this matches.
                val light =
                    Brush.radialGradient(
                        0f to VelvetColors.glow,
                        CLEAR_AT to VelvetColors.glow.copy(alpha = 0f),
                        center = centre,
                        radius = radiusY,
                    )
                // Stretched sideways about its middle into the ellipse, which is wider than the page: the rect,
                // stretched with it, still covers the page.
                onDrawBehind { scale(radiusX / radiusY, 1f, pivot = centre) { drawRect(light) } }
            }
    )
}

/**
 * Moves this with the page it belongs to, read while placing: [scrolled] is how far the page has moved, in pixels, or
 * null once its top has gone far enough that this is off the screen. Scrolling moves it and recomposes nothing.
 */
public fun Modifier.followPage(scrolled: () -> Int?): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        placeable.place(0, scrolled()?.let { -it } ?: -placeable.height)
    }
}
