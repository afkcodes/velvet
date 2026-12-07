package codes.afk.velvet.core.designsystem.focus

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import kotlin.math.max

/** Skia turns a blur radius into a standard deviation as `0.57735 * radius + 0.5`. */
private const val SIGMA_PER_RADIUS = 0.57735f
private const val SIGMA_BIAS = 0.5f

/**
 * A soft shadow with the parameters of a CSS `box-shadow` (offset, blur radius, spread), drawn behind a rounded card in
 * black. One paint with one blur is made when the card is measured, and drawing only moves it, so nothing is allocated
 * per frame.
 *
 * It is a blurred shape and not an elevation shadow, because those come from the light source of the window and cannot
 * be offset, spread or tinted to the design.
 */
internal class SoftShadow(
    private val offsetX: Dp,
    private val offsetY: Dp,
    private val blur: Dp,
    private val spread: Dp,
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var blurPx = -1f

    /**
     * Draws the shadow of a card as big as this scope, in [color] (black unless a glow) at [strength] (0 to 1) of its
     * full opacity. [travel] is how far, as a fraction of [offsetX], the shadow is thrown sideways.
     */
    fun DrawScope.drawShadow(strength: Float, cornerRadius: Dp, travel: Float = 1f, color: Color = Color.Black) {
        drawShadowOf(size.width, size.height, strength, cornerRadius, travel, color)
    }

    /**
     * The same for a card [width] by [height] standing at this scope's origin, in whatever this scope is scaled to: a
     * cover in flight has its shadow drawn in its own scale, so the blur is made once a flight and moves with it.
     */
    fun DrawScope.drawShadowOf(
        width: Float,
        height: Float,
        strength: Float,
        cornerRadius: Dp,
        travel: Float = 1f,
        color: Color = Color.Black,
    ) {
        if (strength <= 0f) return
        useBlur(blur.toPx())
        paint.color = color.copy(alpha = color.alpha * strength.coerceAtMost(1f)).toArgb()
        val spreadPx = spread.toPx()
        val shift = Offset(offsetX.toPx() * travel, offsetY.toPx())
        val corner = max(0f, cornerRadius.toPx() + spreadPx)
        drawIntoCanvas {
            it.nativeCanvas.drawRoundRect(
                shift.x - spreadPx,
                shift.y - spreadPx,
                width + shift.x + spreadPx,
                height + shift.y + spreadPx,
                corner,
                corner,
                paint,
            )
        }
    }

    /** CSS says the blur radius is twice the standard deviation of the Gaussian. */
    private fun useBlur(cssBlurPx: Float) {
        if (cssBlurPx == blurPx) return
        blurPx = cssBlurPx
        val sigma = cssBlurPx / 2f
        val radius = ((sigma - SIGMA_BIAS) / SIGMA_PER_RADIUS).coerceAtLeast(1f)
        paint.maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
    }
}
