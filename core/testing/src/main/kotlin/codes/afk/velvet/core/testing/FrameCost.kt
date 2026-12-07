package codes.afk.velvet.core.testing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import androidx.core.graphics.createBitmap

/** A draw or a buffer that covers at least this share of the screen is counted as covering all of it. */
private const val FULL_SCREEN = 0.9f

/** A fill that covers this much of the screen covers every pixel of it (to a rounding). */
private const val WHOLE_SCREEN = 0.9999f

/** A paint's alpha when it hides what is under it. */
private const val OPAQUE = 255
private const val NONE_UNSEEN = Int.MAX_VALUE

/**
 * What one frame of a view asks of a GPU that fills pixels slowly, as near as a test can tell without one: how many
 * times over the screen's pixels are painted ([screens]: the area of each draw, as clipped on screen, over the
 * screen's), how many draws paint nearly the whole screen ([fullScreenDraws]), and how many offscreen buffers the frame
 * is drawn through ([layers]), [fullScreenLayers] of them nearly as large as the screen. It counts what Compose draws
 * (rectangles, rounded rectangles, paths and pictures) and a window's background; words are not counted, their pixels
 * are few. An outline (a stroke) paints only its ring, its length times its width, not the box it goes round.
 *
 * A fill of the whole screen in one opaque colour (the window's background, a page's colour) is no pass: the GPU's
 * renderer makes it the colour the frame is cleared to (Skia does so for a draw whose clip and rectangle hold the whole
 * target and whose paint is one solid colour, and a Compose window is redrawn whole every frame). Those are counted
 * apart, as [clears].
 *
 * Drawn in software (a test has no GPU), every graphics layer with an alpha below 1 is a buffer here, even one a device
 * draws straight onto the screen (`CompositingStrategy.ModulateAlpha`): a device makes no more buffers than this. One
 * at no alpha is none, and nothing drawn in it is painted: a device skips it.
 */
public data class FrameCost(
    val screens: Float,
    val fullScreenDraws: Int,
    val layers: Int,
    val fullScreenLayers: Int,
    val clears: Int,
)

/**
 * Draws this view once, as its window would, and says what that frame cost. Call it on the UI thread; on a window's
 * root view (`rootView`), it counts the window's background too.
 */
public fun View.frameCost(): FrameCost {
    val canvas = CountingCanvas(createBitmap(width, height))
    draw(canvas)
    return canvas.tally.cost()
}

/**
 * A software canvas that paints as any other and keeps a [tally] of what it painted, and where. A layer at no alpha (a
 * glyph faded out, say) is counted as nothing, neither a buffer nor what is drawn in it: a device does not draw a
 * render node whose alpha is none.
 */
private class CountingCanvas(bitmap: Bitmap) : Canvas(bitmap) {
    val tally = Tally(this, bitmap.width.toFloat(), bitmap.height.toFloat())

    /** The save count under the outermost layer at no alpha, while one is open: what is drawn in it is not seen. */
    private var unseenFrom = NONE_UNSEEN
    private val seen: Boolean
        get() = unseenFrom == NONE_UNSEEN

    override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
        if (seen) tally.painted(left, top, right, bottom, paint, solid = true)
        super.drawRect(left, top, right, bottom, paint)
    }

    override fun drawRoundRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        rx: Float,
        ry: Float,
        paint: Paint,
    ) {
        if (seen) tally.painted(left, top, right, bottom, paint)
        super.drawRoundRect(left, top, right, bottom, rx, ry, paint)
    }

    override fun drawPath(path: Path, paint: Paint) {
        val area = RectF()
        @Suppress("DEPRECATION") path.computeBounds(area, true)
        if (seen) tally.painted(area.left, area.top, area.right, area.bottom, paint)
        super.drawPath(path, paint)
    }

    override fun drawBitmap(bitmap: Bitmap, left: Float, top: Float, paint: Paint?) {
        if (seen) tally.painted(left, top, left + bitmap.width, top + bitmap.height, paint)
        super.drawBitmap(bitmap, left, top, paint)
    }

    override fun drawBitmap(bitmap: Bitmap, src: Rect?, dst: Rect, paint: Paint?) {
        if (seen) tally.painted(dst.left.toFloat(), dst.top.toFloat(), dst.right.toFloat(), dst.bottom.toFloat(), paint)
        super.drawBitmap(bitmap, src, dst, paint)
    }

    // A graphics layer drawn in software, with an alpha, a colour filter or offscreen compositing.
    override fun saveLayer(left: Float, top: Float, right: Float, bottom: Float, paint: Paint?): Int =
        layer(left, top, right, bottom, paint, super.saveLayer(left, top, right, bottom, paint))

    @Deprecated("The platform deprecates it, but Compose's own `Canvas.saveLayer` still calls it.")
    @Suppress("DEPRECATION") // Counted as long as Compose calls it: a painter drawn at an alpha it cannot take itself.
    override fun saveLayer(left: Float, top: Float, right: Float, bottom: Float, paint: Paint?, saveFlags: Int): Int =
        layer(left, top, right, bottom, paint, super.saveLayer(left, top, right, bottom, paint, saveFlags))

    /** A layer was opened at [under] (the save count before it): a buffer, unless at no alpha or inside one that is. */
    private fun layer(left: Float, top: Float, right: Float, bottom: Float, paint: Paint?, under: Int): Int {
        when {
            !seen -> Unit
            paint != null && paint.alpha == 0 -> unseenFrom = under
            else -> tally.buffered(left, top, right, bottom)
        }
        return under
    }

    override fun restore() {
        super.restore()
        if (saveCount <= unseenFrom) unseenFrom = NONE_UNSEEN
    }

    override fun restoreToCount(saveCount: Int) {
        super.restoreToCount(saveCount)
        if (saveCount <= unseenFrom) unseenFrom = NONE_UNSEEN
    }
}

/** The count a [CountingCanvas] keeps, in the screen's pixels: where each draw and each buffer lands on [canvas]. */
private class Tally(private val canvas: Canvas, width: Float, height: Float) {
    private val screen = RectF(0f, 0f, width, height)
    private val screenArea = width * height
    private val transform = Matrix()
    private val clip = Rect()
    private val onScreen = RectF()
    private val clipOnScreen = RectF()
    private var painted = 0f
    private var fullScreenDraws = 0
    private var layers = 0
    private var fullScreenLayers = 0
    private var clears = 0

    fun cost() = FrameCost(painted / screenArea, fullScreenDraws, layers, fullScreenLayers, clears)

    /** A draw of the rectangle with [paint]; a [solid] one (a plain rectangle) of one opaque colour may be a clear. */
    fun painted(left: Float, top: Float, right: Float, bottom: Float, paint: Paint?, solid: Boolean = false) {
        if (paint != null && paint.alpha == 0) return
        val share = shareOf(left, top, right, bottom) * ringShare(left, top, right, bottom, paint)
        when {
            paint?.style == Paint.Style.STROKE -> painted += share * screenArea
            solid && share >= WHOLE_SCREEN && paint != null && paint.isOneOpaqueColour() -> clears++
            else -> {
                painted += share * screenArea
                if (share >= FULL_SCREEN) fullScreenDraws++
            }
        }
    }

    /**
     * The share of the box an outline in [paint] paints: its ring, as long as the box goes round, as wide as its line.
     */
    private fun ringShare(left: Float, top: Float, right: Float, bottom: Float, paint: Paint?): Float {
        if (paint?.style != Paint.Style.STROKE) return 1f
        val width = right - left
        val height = bottom - top
        if (width <= 0f || height <= 0f) return 0f
        val line = paint.strokeWidth.coerceAtLeast(1f)
        return (2f * (width + height) * line / (width * height)).coerceAtMost(1f)
    }

    private fun Paint.isOneOpaqueColour(): Boolean =
        alpha == OPAQUE && shader == null && colorFilter == null && xfermode == null && maskFilter == null

    fun buffered(left: Float, top: Float, right: Float, bottom: Float) {
        layers++
        if (shareOf(left, top, right, bottom) >= FULL_SCREEN) fullScreenLayers++
    }

    /** The share of the screen the rectangle covers, in the canvas's present coordinates and inside its clip. */
    private fun shareOf(left: Float, top: Float, right: Float, bottom: Float): Float {
        @Suppress("DEPRECATION") canvas.getMatrix(transform)
        onScreen.set(left, top, right, bottom)
        transform.mapRect(onScreen)
        val clipped = canvas.getClipBounds(clip)
        clipOnScreen.set(clip)
        transform.mapRect(clipOnScreen)
        val seen = clipped && onScreen.intersect(clipOnScreen) && onScreen.intersect(screen)
        return if (seen) onScreen.width() * onScreen.height() / screenArea else 0f
    }
}
