package codes.afk.velvet.core.designsystem.artwork

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

private const val OPAQUE = 255f
private const val ROUNDING = 0.5f
private const val CENTER_WEIGHT = 2f
private const val KERNEL_NORMALISER = 0.25f
private const val MASK = 0xFF

/**
 * A tiny, already blurred copy of this painter's image: [widthPx] x [heightPx] pixels of artwork inside a transparent
 * frame of [borderPx], smoothed by [blurPasses] passes of a 1-2-1 filter. Drawn scaled up with smooth filtering it is a
 * soft blur of the artwork that fades out at the edge, which is how Velvet gets one without `RenderEffect` (Android 11
 * and below, Fire OS, do not have it).
 *
 * A few hundred pixels, so cheap enough for the main thread; callers cache it and rebuild only when the artwork
 * changes.
 */
internal fun Painter.thumbnail(
    widthPx: Int,
    heightPx: Int,
    borderPx: Int,
    blurPasses: Int,
    density: Density,
    layoutDirection: LayoutDirection,
): ImageBitmap {
    val bitmap = ImageBitmap(widthPx + 2 * borderPx, heightPx + 2 * borderPx)
    CanvasDrawScope().draw(
        density,
        layoutDirection,
        Canvas(bitmap),
        Size(bitmap.width.toFloat(), bitmap.height.toFloat()),
    ) {
        translate(borderPx.toFloat(), borderPx.toFloat()) {
            with(this@thumbnail) { draw(Size(widthPx.toFloat(), heightPx.toFloat())) }
        }
    }
    if (blurPasses > 0) bitmap.blur(blurPasses)
    return bitmap
}

/** Blurs in premultiplied alpha, so the transparent frame fades the colour out instead of darkening it. */
private fun ImageBitmap.blur(passes: Int) {
    val pixels = IntArray(width * height)
    asAndroidBitmap().getPixels(pixels, 0, width, 0, 0, width, height)
    val channels = Array(CHANNELS) { FloatArray(pixels.size) }
    pixels.forEachIndexed { index, argb ->
        val alpha = (argb ushr ALPHA_SHIFT and MASK) / OPAQUE
        channels[ALPHA][index] = alpha
        channels[RED][index] = (argb ushr RED_SHIFT and MASK) / OPAQUE * alpha
        channels[GREEN][index] = (argb ushr GREEN_SHIFT and MASK) / OPAQUE * alpha
        channels[BLUE][index] = (argb and MASK) / OPAQUE * alpha
    }
    channels.forEach { channel -> repeat(passes) { smooth(channel, width, height) } }
    for (index in pixels.indices) {
        val alpha = channels[ALPHA][index]
        pixels[index] =
            if (alpha <= 0f) 0
            else
                (toByte(alpha) shl ALPHA_SHIFT) or
                    (toByte(channels[RED][index] / alpha) shl RED_SHIFT) or
                    (toByte(channels[GREEN][index] / alpha) shl GREEN_SHIFT) or
                    toByte(channels[BLUE][index] / alpha)
    }
    asAndroidBitmap().setPixels(pixels, 0, width, 0, 0, width, height)
}

private fun toByte(unit: Float): Int = (unit.coerceIn(0f, 1f) * OPAQUE + ROUNDING).toInt()

private fun blend(before: Float, center: Float, after: Float): Float =
    (before + CENTER_WEIGHT * center + after) * KERNEL_NORMALISER

/** One 1-2-1 pass along rows, then along columns; the edge pixel counts twice. */
private fun smooth(channel: FloatArray, width: Int, height: Int) {
    val line = FloatArray(maxOf(width, height))
    for (y in 0 until height) {
        for (x in 0 until width) line[x] = channel[y * width + x]
        for (x in 0 until width) {
            channel[y * width + x] = blend(line[maxOf(x - 1, 0)], line[x], line[minOf(x + 1, width - 1)])
        }
    }
    for (x in 0 until width) {
        for (y in 0 until height) line[y] = channel[y * width + x]
        for (y in 0 until height) {
            channel[y * width + x] = blend(line[maxOf(y - 1, 0)], line[y], line[minOf(y + 1, height - 1)])
        }
    }
}

private const val CHANNELS = 4
private const val ALPHA = 0
private const val RED = 1
private const val GREEN = 2
private const val BLUE = 3
private const val ALPHA_SHIFT = 24
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
