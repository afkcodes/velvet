package codes.afk.velvet.core.designsystem.focus

import android.graphics.Matrix
import kotlin.math.cos
import kotlin.math.sin

/**
 * A card tilted in space as a canvas matrix: CSS's `perspective(d) scale(s) rotateY(yaw) rotateX(pitch)` about a pivot,
 * so that a positive yaw sends the card's right edge away from the viewer and a positive pitch its top edge away, as
 * the prototype's `tiltIn` does.
 *
 * It is a plane seen in perspective, so a 3 x 3 matrix with perspective terms is all it takes; it is applied to the
 * canvas (the way `android.graphics.Camera` does) rather than through a layer's `rotationY`, because that way the
 * convention is ours and the same on every device and in the screenshot tests. One instance is reused, so tilting
 * allocates nothing.
 */
internal class Perspective {
    private val matrix = Matrix()
    private val values = FloatArray(MATRIX_SIZE)

    /**
     * The matrix for a card scaled by [scale] and turned [yaw] and [pitch] degrees, seen from [distance] pixels, about
     * the point [pivotX], [pivotY]. Valid until the next call.
     */
    fun matrixFor(scale: Float, yaw: Float, pitch: Float, distance: Float, pivotX: Float, pivotY: Float): Matrix {
        val a = Math.toRadians(yaw.toDouble())
        val b = Math.toRadians(pitch.toDouble())
        val cosA = cos(a).toFloat()
        val sinA = sin(a).toFloat()
        val cosB = cos(b).toFloat()
        val sinB = sin(b).toFloat()
        // Row by row, for a point (x, y, 1) measured from the pivot: x' = row 0, y' = row 1, and w = row 2.
        val xx = scale * cosA
        val xy = scale * sinA * sinB
        val yy = scale * cosB
        val wx = scale * sinA / distance
        val wy = -scale * sinB * cosA / distance
        // Moving the pivot to the origin and back: T(pivot) * M * T(-pivot).
        val w = 1f - wx * pivotX - wy * pivotY
        values[X_SCALE] = xx + pivotX * wx
        values[X_SKEW] = xy + pivotX * wy
        values[X_TRANSLATE] = -xx * pivotX - xy * pivotY + pivotX * w
        values[Y_SKEW] = pivotY * wx
        values[Y_SCALE] = yy + pivotY * wy
        values[Y_TRANSLATE] = -yy * pivotY + pivotY * w
        values[PERSPECTIVE_X] = wx
        values[PERSPECTIVE_Y] = wy
        values[PERSPECTIVE_W] = w
        matrix.setValues(values)
        return matrix
    }

    private companion object {
        const val MATRIX_SIZE = 9
        const val X_SCALE = Matrix.MSCALE_X
        const val X_SKEW = Matrix.MSKEW_X
        const val X_TRANSLATE = Matrix.MTRANS_X
        const val Y_SKEW = Matrix.MSKEW_Y
        const val Y_SCALE = Matrix.MSCALE_Y
        const val Y_TRANSLATE = Matrix.MTRANS_Y
        const val PERSPECTIVE_X = Matrix.MPERSP_0
        const val PERSPECTIVE_Y = Matrix.MPERSP_1
        const val PERSPECTIVE_W = Matrix.MPERSP_2
    }
}
