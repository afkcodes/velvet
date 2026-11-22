package codes.afk.velvet.core.designsystem.component

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

/** How soft the picture gets where the text sits. */
private val SoftRadius = 26.dp

/**
 * Where a hero's picture goes out of focus: from [edge], with the soft copy's opacity at each of [stops] (counted from
 * that edge, as for [artShade]).
 */
@Immutable public data class SoftFocus(val edge: ShadeEdge, val stops: List<ShadeStop>)

/**
 * A hero's key art, as the Apple TV app draws it: the picture, sharp, and over it the same picture out of focus where
 * [soft] says, so the title and buttons sit on a soft band of the film rather than on its detail. Put the dark
 * [artShade] over this.
 *
 * The soft copy is a `RenderEffect` blur of the same decoded picture (Android 12 and later); the platform keeps its
 * result while only the hero's position changes, so scrolling and paging do not blur it again. Below Android 12 (Fire
 * OS) the picture stays sharp and the shade alone carries the text.
 */
@Composable
public fun HeroArt(
    painter: Painter,
    soft: SoftFocus,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
) {
    Box(modifier) {
        Image(painter, null, Modifier.matchParentSize(), alignment, ContentScale.Crop)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Image(
                painter,
                null,
                Modifier.matchParentSize()
                    .fadeFrom(soft.edge, soft.stops)
                    .blur(SoftRadius, BlurredEdgeTreatment.Rectangle),
                alignment,
                ContentScale.Crop,
            )
        }
    }
}

/** Keeps what is drawn inside only as far as [stops] say, counted from [edge]: a mask, applied after the blur. */
private fun Modifier.fadeFrom(edge: ShadeEdge, stops: List<ShadeStop>): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}
    .drawWithCache {
        val (start, end) =
            when (edge) {
                ShadeEdge.Top -> Offset.Zero to Offset(0f, size.height)
                ShadeEdge.Bottom -> Offset(0f, size.height) to Offset.Zero
                ShadeEdge.Left -> Offset.Zero to Offset(size.width, 0f)
            }
        val mask =
            Brush.linearGradient(
                *stops.map { it.position to Color.Black.copy(alpha = it.alpha) }.toTypedArray(),
                start = start,
                end = end,
            )
        onDrawWithContent {
            drawContent()
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }
