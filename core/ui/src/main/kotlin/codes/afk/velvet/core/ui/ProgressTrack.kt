package codes.afk.velvet.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/** The unfilled part of a progress track: white at 28% over the picture, so it shows on light and dark artwork. */
private val TrackColor = Color.White.copy(alpha = 0.28f)

/**
 * How far into a video the user is: a solid track and a solid fill, never dashed. [fraction] is 0 to 1. [fill] is white
 * on a card (as in the prototype) and the title's tint in the hero.
 */
@Composable
public fun ProgressTrack(
    fraction: Float,
    thickness: Dp,
    modifier: Modifier = Modifier,
    fill: Color = Color.White,
) {
    Box(modifier.fillMaxWidth().height(thickness).clip(VelvetShapes.pill).background(TrackColor)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(fill))
    }
}
