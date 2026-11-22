package codes.afk.velvet.core.designsystem.fog

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntSize
import codes.afk.velvet.core.designsystem.artwork.thumbnail
import kotlin.math.max
import kotlin.math.roundToInt

/** The longest edge of the copy: at the size of a hero cloud, each pixel is a blur of about 15 dp. */
private const val LONG_EDGE_PX = 48
private const val BLUR_PASSES = 3

/**
 * Draws [artwork] as a copy downscaled to a few dozen pixels, scaled up with smooth filtering and cropped to fill the
 * box: the stand-in for a live blur where there is no `RenderEffect`. Built when the box is measured, never while it
 * animates.
 */
internal fun Modifier.downscaledCopy(artwork: Painter, alignment: Alignment): Modifier = drawWithCache {
    val natural = artwork.intrinsicSize.takeIf { it.isSpecified && it.width > 0f && it.height > 0f } ?: size
    val ratio = natural.width / natural.height
    val width = if (ratio >= 1f) LONG_EDGE_PX else max(1, (LONG_EDGE_PX * ratio).roundToInt())
    val height = if (ratio >= 1f) max(1, (LONG_EDGE_PX / ratio).roundToInt()) else LONG_EDGE_PX
    val copy =
        artwork.thumbnail(
            width,
            height,
            borderPx = 0,
            blurPasses = BLUR_PASSES,
            density = this,
            layoutDirection = layoutDirection,
        )
    onDrawBehind { drawCropped(copy, alignment) }
}

private fun DrawScope.drawCropped(image: ImageBitmap, alignment: Alignment) {
    val scale = ContentScale.Crop.computeScaleFactor(Size(image.width.toFloat(), image.height.toFloat()), size)
    val shown = IntSize((image.width * scale.scaleX).roundToInt(), (image.height * scale.scaleY).roundToInt())
    val offset = alignment.align(shown, IntSize(size.width.roundToInt(), size.height.roundToInt()), layoutDirection)
    clipRect {
        drawImage(
            image,
            dstOffset = offset,
            dstSize = shown,
            colorFilter = FogTone,
            filterQuality = FilterQuality.High,
        )
    }
}
