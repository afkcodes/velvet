package codes.afk.velvet.core.designsystem.flight

import android.graphics.Path.Direction
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import codes.afk.velvet.core.designsystem.focus.SoftShadow
import codes.afk.velvet.core.designsystem.motion.CoverShadow
import codes.afk.velvet.core.designsystem.motion.Poses

/** A painter of [this] shadow, at [ratio] of its size: its blur is made once, the first time it draws. */
internal fun CoverShadow.painter(ratio: Float = 1f): SoftShadow =
    SoftShadow(offsetX = 0.dp, offsetY = y * ratio, blur = blur * ratio, spread = -spread * ratio)

/**
 * Draws a flyer: the card's drawing scaled into its rectangle, cut to what shows of it with a corner that travels from
 * one end's to the other's, its foot fading as far as it has come to an end that fades, and behind it its shadow. It
 * keeps what it draws with (a path, the shadows' blurs, a brush): a frame makes only the rectangle that shows.
 */
internal class FlyerPainter {
    private val clip = Path()
    private val flyerShadow = Poses.FlyerShadow.painter()
    private var fadeBrush: Brush? = null
    private var fadeBrushOf: FootFade? = null

    /** [flight] with its picture's rectangle at [r] and its corner [cornerPx], in the stage's pixels. */
    fun DrawScope.drawFlyer(flight: Flight, r: Rect, cornerPx: Float) {
        val layer = flight.picture.layer ?: return
        if (layer.size.width <= 0 || layer.size.height <= 0 || r.width <= 0f) return
        val left = flyerDistance(r, flight.rest)
        val moved = flyerDistance(r, flight.start)
        val p = progressOf(moved, left).coerceIn(0f, 1f)
        // What shows of the picture: what the end it left shows, opening or closing to what the other shows.
        val shown =
            Rect(
                r.left + lerp(flight.fromWindow.left, flight.toWindow.left, p) * r.width,
                r.top + lerp(flight.fromWindow.top, flight.toWindow.top, p) * r.height,
                r.left + lerp(flight.fromWindow.right, flight.toWindow.right, p) * r.width,
                r.top + lerp(flight.fromWindow.bottom, flight.toWindow.bottom, p) * r.height,
            )
        drawShadows(flight, shown, r.width / flight.largerWidth, left, moved)
        clip.rewind()
        clip
            .asAndroidPath()
            .addRoundRect(shown.left, shown.top, shown.right, shown.bottom, cornerPx, cornerPx, Direction.CW)
        clipPath(clip) {
            val fade = flight.footFade
            val fading =
                if (fade == null) 0f else flyerEndShare(flight.plan.from.fade != null, flight.plan.to.fade != null, p)
            if (fade == null || fading <= 0f) drawPicture(flight, layer, r)
            else drawFading(flight, layer, r, shown, fade, fading)
        }
    }

    /** The card's drawing, its picture ([Flight.pictureInLayer]) scaled into [r]. */
    private fun DrawScope.drawPicture(flight: Flight, layer: GraphicsLayer, r: Rect) {
        val inLayer = flight.pictureInLayer
        val s = r.width / inLayer.width
        translate(r.left - inLayer.left * s, r.top - inLayer.top * s) {
            scale(s, s, pivot = Offset.Zero) { drawLayer(layer) }
        }
    }

    /** The picture with [share] of its foot taken out, as the mask where it rests does: one pass more. */
    private fun DrawScope.drawFading(
        flight: Flight,
        layer: GraphicsLayer,
        r: Rect,
        shown: Rect,
        fade: FootFade,
        share: Float,
    ) {
        val brush = fadeBrushFor(fade)
        drawIntoCanvas { canvas ->
            val saved = canvas.nativeCanvas.saveLayer(shown.left, shown.top, shown.right, shown.bottom, null)
            drawPicture(flight, layer, r)
            // The mask in shares of what shows, so one brush serves the whole flight.
            translate(shown.left, shown.top) {
                scale(shown.width, shown.height, pivot = Offset.Zero) {
                    drawRect(brush, size = UNIT, alpha = share, blendMode = BlendMode.DstOut)
                }
            }
            canvas.nativeCanvas.restoreToCount(saved)
        }
    }

    private fun fadeBrushFor(fade: FootFade): Brush {
        val kept = fadeBrush
        if (kept != null && fadeBrushOf === fade) return kept
        return Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0f),
                1f to Color.Black,
                startY = fade.from,
                endY = fade.to,
            )
            .also {
                fadeBrush = it
                fadeBrushOf = fade
            }
    }

    /**
     * What is behind the flyer, in its own scale ([scale] of its larger picture) as a `box-shadow` is: the shadow of
     * the end it is near, and away from both Uta's `.flyer`. So an end's shadow neither goes in one frame as the flight
     * leaves it nor comes in one as it lands.
     */
    private fun DrawScope.drawShadows(flight: Flight, shown: Rect, scale: Float, left: Float, moved: Float) {
        if (scale <= 0f) return
        val over = Poses.FlyerShadowFadeOver.toPx()
        val nearLanding = endShadowShare(left, over)
        val nearLeaving = if (flight.fromGround) endShadowShare(moved, over) else 0f
        val landing = sharedShadowShare(nearLanding, nearLeaving)
        val leaving = sharedShadowShare(nearLeaving, nearLanding)
        val width = shown.width / scale
        val height = shown.height / scale
        translate(shown.left, shown.top) {
            scale(scale, scale, pivot = Offset.Zero) {
                val own = (1f - landing - leaving) * Poses.FlyerShadow.alpha
                with(flyerShadow) { drawShadowOf(width, height, own, 0.dp) }
                val from = flight.plan.from.shadow
                val to = flight.plan.to.shadow
                if (from != null) flight.leavingShadow?.run { drawShadowOf(width, height, leaving * from.alpha, 0.dp) }
                if (to != null) flight.landingShadow?.run { drawShadowOf(width, height, landing * to.alpha, 0.dp) }
            }
        }
    }

    private companion object {
        val UNIT = Size(1f, 1f)
    }
}
