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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.times
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** How soft the picture gets where the text sits. */
private val SoftRadius = 26.dp

/**
 * Where a hero's picture goes out of focus: from [edge], with the soft copy's opacity at each of [stops] (counted from
 * that edge, as for [artShade]).
 */
@Immutable public data class SoftFocus(val edge: ShadeEdge, val stops: List<ShadeStop>)

/** A hero's art drawn whole: the opacity [HeroArt] takes when it is not given one. */
private val Whole: () -> Float = { 1f }

/**
 * A hero's key art, as the Apple TV app draws it: the picture, sharp, and over it the same picture out of focus where
 * [soft] says, so the title and buttons sit on a soft band of the film rather than on its detail. Put the dark
 * [artShade] over this.
 *
 * The soft copy is a `RenderEffect` blur of the same decoded picture (Android 12 and later); the platform keeps its
 * result while only the hero's position changes, so scrolling and paging do not blur it again. Below Android 12 (Fire
 * OS) the picture stays sharp and the shade alone carries the text.
 *
 * [alpha], read while drawing, fades the art without a buffer of its own: the sharp picture is painted at that opacity
 * straight onto the screen (an art fading in over another costs one more pass over the screen, and no more), and the
 * soft copy, which is drawn through a buffer anyway, is laid down at it.
 */
@Composable
public fun HeroArt(
    painter: Painter,
    soft: SoftFocus,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    alpha: () -> Float = Whole,
) {
    Box(modifier.clipToBounds().croppedPicture(painter, alignment, alpha)) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Image(
                painter,
                null,
                Modifier.matchParentSize()
                    .fadeFrom(soft.edge, soft.stops, alpha)
                    .blur(SoftRadius, BlurredEdgeTreatment.Rectangle),
                alignment,
                ContentScale.Crop,
            )
        }
    }
}

/**
 * Paints [painter] as an `Image` with `ContentScale.Crop` at [alignment] would (the same size and place, to the pixel),
 * at the opacity [alpha] gives as it draws.
 */
private fun Modifier.croppedPicture(painter: Painter, alignment: Alignment, alpha: () -> Float): Modifier = drawBehind {
    val opacity = alpha()
    if (opacity <= 0f || size.width == 0f || size.height == 0f) return@drawBehind
    val own = painter.intrinsicSize
    val source =
        Size(
            if (own.isSpecified && own.width.isFinite()) own.width else size.width,
            if (own.isSpecified && own.height.isFinite()) own.height else size.height,
        )
    val drawn = source * ContentScale.Crop.computeScaleFactor(source, size)
    val place =
        alignment.align(
            IntSize(drawn.width.roundToInt(), drawn.height.roundToInt()),
            IntSize(size.width.roundToInt(), size.height.roundToInt()),
            layoutDirection,
        )
    translate(place.x.toFloat(), place.y.toFloat()) { with(painter) { draw(drawn, opacity) } }
}

/**
 * Keeps what is drawn inside only as far as [stops] say, counted from [edge]: a mask, applied after the blur. The
 * buffer the mask needs is laid down at [alpha].
 */
private fun Modifier.fadeFrom(edge: ShadeEdge, stops: List<ShadeStop>, alpha: () -> Float): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
    this.alpha = alpha()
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
