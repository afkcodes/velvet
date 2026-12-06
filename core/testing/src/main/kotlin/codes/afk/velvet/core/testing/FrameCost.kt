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

/**
 * What one frame of a view asks of a GPU that fills pixels slowly, as near as a test can tell without one: how many
 * times over the screen's pixels are painted ([screens]: the area of each draw, as clipped on screen, over the
 * screen's), how many draws paint nearly the whole screen ([fullScreenDraws]), and how many offscreen buffers the frame
 * is drawn through ([layers]), [fullScreenLayers] of them nearly as large as the screen. It counts what Compose draws
 * (rectangles, rounded rectangles, paths and pictures); words are not counted, their pixels are few.
 *
 * Drawn in software (a test has no GPU), every graphics layer with an alpha below 1 is a buffer here, even one a device
 * draws straight onto the screen (`CompositingStrategy.ModulateAlpha`): a device makes no more buffers than this.
 */
public data class FrameCost(val screens: Float, val fullScreenDraws: Int, val layers: Int, val fullScreenLayers: Int)

/** Draws this view once, as its window would, and says what that frame cost. Call it on the UI thread. */
public fun View.frameCost(): FrameCost {
    val canvas = CountingCanvas(createBitmap(width, height))
    draw(canvas)
    return canvas.tally.cost()
}

/** A software canvas that paints as any other and keeps a [tally] of what it painted, and where. */
private class CountingCanvas(bitmap: Bitmap) : Canvas(bitmap) {
    val tally = Tally(this, bitmap.width.toFloat(), bitmap.height.toFloat())

    override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
        tally.painted(left, top, right, bottom, paint)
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
        tally.painted(left, top, right, bottom, paint)
        super.drawRoundRect(left, top, right, bottom, rx, ry, paint)
    }

    override fun drawPath(path: Path, paint: Paint) {
        val area = RectF()
        @Suppress("DEPRECATION") path.computeBounds(area, true)
        tally.painted(area.left, area.top, area.right, area.bottom, paint)
        super.drawPath(path, paint)
    }

    override fun drawBitmap(bitmap: Bitmap, left: Float, top: Float, paint: Paint?) {
        tally.painted(left, top, left + bitmap.width, top + bitmap.height, paint)
        super.drawBitmap(bitmap, left, top, paint)
    }

    override fun drawBitmap(bitmap: Bitmap, src: Rect?, dst: Rect, paint: Paint?) {
        tally.painted(dst.left.toFloat(), dst.top.toFloat(), dst.right.toFloat(), dst.bottom.toFloat(), paint)
        super.drawBitmap(bitmap, src, dst, paint)
    }

    // A graphics layer drawn in software, with an alpha, a colour filter or offscreen compositing.
    override fun saveLayer(left: Float, top: Float, right: Float, bottom: Float, paint: Paint?): Int {
        tally.buffered(left, top, right, bottom)
        return super.saveLayer(left, top, right, bottom, paint)
    }

    @Deprecated("The platform deprecates it, but Compose's own `Canvas.saveLayer` still calls it.")
    @Suppress("DEPRECATION") // Counted as long as Compose calls it: a painter drawn at an alpha it cannot take itself.
    override fun saveLayer(left: Float, top: Float, right: Float, bottom: Float, paint: Paint?, saveFlags: Int): Int {
        tally.buffered(left, top, right, bottom)
        return super.saveLayer(left, top, right, bottom, paint, saveFlags)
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

    fun cost() = FrameCost(painted / screenArea, fullScreenDraws, layers, fullScreenLayers)

    fun painted(left: Float, top: Float, right: Float, bottom: Float, paint: Paint?) {
        if (paint != null && paint.alpha == 0) return
        val share = shareOf(left, top, right, bottom)
        painted += share * screenArea
        if (share >= FULL_SCREEN) fullScreenDraws++
    }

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
