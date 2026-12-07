package codes.afk.velvet.core.ui

import android.graphics.Bitmap
import codes.afk.velvet.core.common.traced
import coil3.size.Size
import coil3.transform.Transformation

/** Opacity at or below which a pixel is not lettering: 4 % of 255. */
private const val OPAQUE_ABOVE = 10
private const val ALPHA_SHIFT = 24
private const val BYTE_MASK = 0xFF

/** One pixel of safety around the lettering, so anti-aliased edges are never cut. */
private const val SAFETY_PX = 1

/** Pictures smaller than this on a side are too small to have margins worth trimming. */
private const val SMALLEST_TRIMMED_PX = 8

/** A rectangle of pixels: [left] and [top] are inside it, [right] and [bottom] just outside. */
internal data class PixelBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int
        get() = right - left

    val height: Int
        get() = bottom - top
}

/**
 * The box of the lettering in a [width] by [height] logo of [argb] pixels: every pixel more than 4 % opaque, plus one
 * pixel on each side (kept inside the picture). Null when no pixel is that opaque: there is no lettering to measure.
 */
internal fun opaqueBounds(argb: IntArray, width: Int, height: Int): PixelBounds? {
    var left = width
    var top = height
    var right = -1
    var bottom = -1
    for (y in 0 until height) {
        val row = y * width
        for (x in 0 until width) {
            if ((argb[row + x] ushr ALPHA_SHIFT and BYTE_MASK) > OPAQUE_ABOVE) {
                if (x < left) left = x
                if (x > right) right = x
                if (top == height) top = y
                bottom = y
            }
        }
    }
    if (right < 0) return null
    return PixelBounds(
        left = (left - SAFETY_PX).coerceAtLeast(0),
        top = (top - SAFETY_PX).coerceAtLeast(0),
        right = (right + 1 + SAFETY_PX).coerceAtMost(width),
        bottom = (bottom + 1 + SAFETY_PX).coerceAtMost(height),
    )
}

/**
 * The part of this logo that holds the lettering, found from the pixels [argb] already read from it; the logo itself
 * when it is tiny, fully clear or has no margins to trim.
 */
internal fun Bitmap.trimmedTo(argb: IntArray): Bitmap {
    val tiny = width < SMALLEST_TRIMMED_PX || height < SMALLEST_TRIMMED_PX
    val bounds = if (tiny) null else opaqueBounds(argb, width, height)
    val trims = bounds != null && (bounds.width < width || bounds.height < height)
    return if (bounds != null && trims) Bitmap.createBitmap(this, bounds.left, bounds.top, bounds.width, bounds.height)
    else this
}

/**
 * Cuts the transparent margins off a title logo, once, when the image loader decodes it: every layout then measures
 * from the lettering, and the result is kept in the loader's memory cache with the picture.
 */
internal object TrimLogoMargins : Transformation() {
    override val cacheKey: String = "velvet.trimLogo.v1"

    /** Traced as `art.logo.trim`. */
    override suspend fun transform(input: Bitmap, size: Size): Bitmap =
        traced("art.logo.trim") {
            val pixels = IntArray(input.width * input.height)
            input.getPixels(pixels, 0, input.width, 0, 0, input.width, input.height)
            input.trimmedTo(pixels)
        }
}
