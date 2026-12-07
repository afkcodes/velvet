package codes.afk.velvet.core.designsystem.flight

import android.graphics.Path.Direction
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import codes.afk.velvet.core.designsystem.focus.SoftShadow
import codes.afk.velvet.core.designsystem.motion.CoverShadow
import codes.afk.velvet.core.designsystem.motion.Poses
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/** A picture drawn within this much of its own size, in pixels, is drawn at its own size: pixel for pixel. */
private const val OWN_SIZE_PX = .5f

/** A picture's scale within this of 1 is 1: where an end stands, it is drawn exactly as the end draws it. */
private const val OWN_SCALE = 1e-3f

/** A painter of [this] shadow, at [ratio] of its size: its blur is made once, the first time it draws. */
internal fun CoverShadow.painter(ratio: Float = 1f): SoftShadow =
    SoftShadow(offsetX = 0.dp, offsetY = y * ratio, blur = blur * ratio, spread = -spread * ratio)

/**
 * Draws a flyer: the card's drawing (its picture and all that stands on it in its box) scaled into its rectangle and
 * the hero's look over it in the hero's place on the picture, cross-faded by how far it has come, cut to what shows of
 * it with a corner that travels from one end's to the other's, and behind it its shadow. At the card it is the card's
 * drawing and at the hero the hero's look, each exactly as that end draws it, so either end takes over from it, or
 * gives way to it, in one frame. It keeps what it draws with (a path, the shadows' blurs): a frame makes only the
 * rectangles that show.
 */
internal class FlyerPainter {
    private val clip = Path()
    private val flyerShadow = Poses.FlyerShadow.painter()

    /**
     * [flight] with its picture's rectangle at [r] and its corner [cornerPx], in the stage's pixels; [lookAtRest] is
     * how far a look that came only once it had landed has grown in where it rests. [layers] are the bed's, which the
     * card's drawing and what stands on its picture fade in.
     */
    fun DrawScope.drawFlyer(flight: Flight, r: Rect, cornerPx: Float, lookAtRest: Float, layers: FlyerLayers?) {
        val layer = flight.picture.layer ?: return
        if (layer.size.width <= 0 || layer.size.height <= 0 || r.width <= 0f) return
        val left = flyerDistance(r, flight.rest)
        val moved = flyerDistance(r, flight.start)
        val p = progressOf(moved, left).coerceIn(0f, 1f)
        val look = flight.hero.look()
        val share = flight.lookShareNow(look != null, p, lookAtRest)
        val shown = shownOf(flight, r, p)
        drawShadows(flight, shown, r.width / flight.largerWidth, left, moved)
        val overlay = recordOverlay(flight, r, overlayShare(p, fromCard = flight.picture === flight.plan.from), layers)
        // The corner's spring goes a little past a hero's none, and a path given a corner below none is empty: the
        // flyer was cut away for those frames, a flash just before it landed.
        val corner = cornerPx.coerceAtLeast(0f)
        clip.rewind()
        clip
            .asAndroidPath()
            .addRoundRect(shown.left, shown.top, shown.right, shown.bottom, corner, corner, Direction.CW)
        clipPath(clip) {
            when {
                look == null || share <= 0f || layers == null -> drawCard(flight, layer, r, overlay)
                share >= 1f -> drawLook(look, lookRect(flight, r))
                else -> drawBlend(flight, r, look, shown, 1f - share, layers.card, overlay)
            }
        }
    }

    /**
     * What stands on the card's picture, at [share] of itself: none (null); whole, the card's own layer, drawn as the
     * card draws it; or partly, recorded now into the bed's [layers] at that share and drawn where it was recorded, so
     * that it can be drawn later in this frame inside the card's own fade, with no recording inside another.
     */
    private fun DrawScope.recordOverlay(flight: Flight, r: Rect, share: Float, layers: FlyerLayers?): GraphicsLayer? {
        val overlay = flight.picture.overlay
        return when {
            overlay == null || share <= 0f -> null
            share >= 1f || layers == null -> overlay
            else -> fadedOverlay(flight, r, share, overlay, layers.overlay)
        }
    }

    /** [overlay] at [share] of itself, recorded into [faded] where it stands on the picture at [r]. */
    private fun DrawScope.fadedOverlay(
        flight: Flight,
        r: Rect,
        share: Float,
        overlay: GraphicsLayer,
        faded: GraphicsLayer,
    ): GraphicsLayer {
        val s = r.width / flight.pictureInLayer.width
        // The card's own box, where its shade and logo stand, wherever the flyer has it now.
        val x = floor(r.left - flight.pictureInLayer.left * s).toInt()
        val y = floor(r.top - flight.pictureInLayer.top * s).toInt()
        faded.topLeft = IntOffset(x, y)
        faded.alpha = share
        val size = IntSize(ceil(overlay.size.width * s).toInt() + 2, ceil(overlay.size.height * s).toInt() + 2)
        faded.record(size) { translate(-x.toFloat(), -y.toFloat()) { drawPicture(flight, overlay, r) } }
        return faded
    }

    /** The card's drawing: its picture, and over it what stands on the picture ([recordOverlay]'s). */
    private fun DrawScope.drawCard(flight: Flight, layer: GraphicsLayer, r: Rect, overlay: GraphicsLayer?) {
        drawPicture(flight, layer, r)
        when {
            overlay == null -> Unit
            overlay === flight.picture.overlay -> drawPicture(flight, overlay, r)
            else -> drawLayer(overlay)
        }
    }

    /**
     * How much of the hero's look to draw at [p] of the way, [lookAtRest] at the least; none while there is none. The
     * first frame it is there to draw is where it begins to grow in from.
     */
    private fun Flight.lookShareNow(hasLook: Boolean, p: Float, lookAtRest: Float): Float {
        if (!hasLook) return 0f
        if (lookFrom < 0f) lookFrom = p
        return max(lookShare(p), lookAtRest)
    }

    /**
     * What shows of the picture at [r], [p] of the way: what the end it left shows, opening or closing to the other's;
     * on whole pixels at the card's own size ([atOwnScale]).
     */
    private fun shownOf(flight: Flight, r: Rect, p: Float): Rect {
        val shown =
            Rect(
                r.left + lerp(flight.fromWindow.left, flight.toWindow.left, p) * r.width,
                r.top + lerp(flight.fromWindow.top, flight.toWindow.top, p) * r.height,
                r.left + lerp(flight.fromWindow.right, flight.toWindow.right, p) * r.width,
                r.top + lerp(flight.fromWindow.bottom, flight.toWindow.bottom, p) * r.height,
            )
        return if (atOwnScale(flight, r)) shown.onWholePixels() else shown
    }

    /** The card's drawing, its picture ([Flight.pictureInLayer]) scaled into [r]: where it is the card's, exactly. */
    private fun DrawScope.drawPicture(flight: Flight, layer: GraphicsLayer, r: Rect) {
        val inLayer = flight.pictureInLayer
        val s = (r.width / inLayer.width).let { if (abs(it - 1f) < OWN_SCALE) 1f else it }
        val x = r.left - inLayer.left * s
        val y = r.top - inLayer.top * s
        if (s == 1f) {
            translate(x.roundToInt().toFloat(), y.roundToInt().toFloat()) { drawLayer(layer) }
        } else {
            translate(x, y) { scale(s, s, pivot = Offset.Zero) { drawLayer(layer) } }
        }
    }

    /**
     * The cross-fade of the two: the look, and over it the card's drawing at [cardShare], faded as one picture in a
     * layer of its own ([fade], as large as what shows of the look). Where the look is whole that is the two mixed,
     * `card * cardShare + look * (1 - cardShare)`; where it fades into the room, the card's drawing fades with what is
     * left of it. Where the look does not reach (a poster's top and foot, which the hero cuts away), the card's drawing
     * stays whole.
     */
    @Suppress("LongParameterList") // The flight, where it is, and the three pictures it goes between.
    private fun DrawScope.drawBlend(
        flight: Flight,
        r: Rect,
        look: ImageBitmap,
        shown: Rect,
        cardShare: Float,
        fade: GraphicsLayer,
        overlay: GraphicsLayer?,
    ) {
        val layer = flight.picture.layer ?: return
        val at = lookRect(flight, r)
        clipRect(at.left, at.top, at.right, at.bottom, ClipOp.Difference) { drawCard(flight, layer, r, overlay) }
        val inLook = shown.intersect(at)
        if (inLook.isEmpty) return
        clipRect(at.left, at.top, at.right, at.bottom) {
            drawLook(look, at)
            val left = floor(inLook.left).toInt()
            val top = floor(inLook.top).toInt()
            fade.topLeft = IntOffset(left, top)
            fade.alpha = cardShare
            fade.record(IntSize(ceil(inLook.right).toInt() - left, ceil(inLook.bottom).toInt() - top)) {
                translate(-left.toFloat(), -top.toFloat()) { drawCard(flight, layer, r, overlay) }
            }
            drawLayer(fade)
        }
    }

    /** Where the hero's look stands on a picture at [r]: the hero's window on it. */
    private fun lookRect(flight: Flight, r: Rect): Rect =
        Rect(
            r.left + flight.heroWindow.left * r.width,
            r.top + flight.heroWindow.top * r.height,
            r.left + flight.heroWindow.right * r.width,
            r.top + flight.heroWindow.bottom * r.height,
        )

    /** The hero's look in [at]: at its own size where that is the hero's, pixel for pixel as the hero draws it. */
    private fun DrawScope.drawLook(look: ImageBitmap, at: Rect) {
        val own = abs(at.width - look.width) < OWN_SIZE_PX && abs(at.height - look.height) < OWN_SIZE_PX
        if (own) {
            drawImage(look, Offset(at.left.roundToInt().toFloat(), at.top.roundToInt().toFloat()))
        } else {
            translate(at.left, at.top) {
                scale(at.width / look.width, at.height / look.height, pivot = Offset.Zero) { drawImage(look) }
            }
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
}

/**
 * Whether the picture stands at [r] at its card's own size: it is then drawn on whole pixels, and cut there too, so its
 * corners round as the card's own do and the swap as it lands changes no pixel.
 */
private fun atOwnScale(flight: Flight, r: Rect): Boolean = abs(r.width / flight.pictureInLayer.width - 1f) < OWN_SCALE

private fun Rect.onWholePixels(): Rect =
    Rect(
        left.roundToInt().toFloat(),
        top.roundToInt().toFloat(),
        right.roundToInt().toFloat(),
        bottom.roundToInt().toFloat(),
    )
