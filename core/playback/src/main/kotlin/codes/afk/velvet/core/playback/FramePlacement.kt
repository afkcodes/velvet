package codes.afk.velvet.core.playback

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.roundToIntSize
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import codes.afk.velvet.core.model.PictureFit
import kotlin.math.roundToInt

/**
 * Where a video frame stands in the box it is drawn in: [frame] (its size with its pixels' shape) laid out as [fit]
 * says, and in Fit drawn larger so that its picture ([PictureArea], eased through [left], [top], [right] and [bottom]
 * as it changes) is the part fitted whole, centred. The easing is read only while drawing, in the frame's layer:
 * nothing is laid out or recomposed again while it moves.
 *
 * While [zoom] holds the picture between Fit and Fill it is placed there instead, whatever [fit] says, and laid out
 * again as it moves (and only laid out): the surface is given each size in between as Fill gives it its own.
 */
@Stable
internal class FramePlacement(
    val frame: Size,
    val fit: PictureFit,
    private val left: State<Float>,
    private val top: State<Float>,
    private val right: State<Float>,
    private val bottom: State<Float>,
    private val zoom: PictureZoom? = null,
) {
    /** The box the frame was last laid out in, for [reach]; plain, as nothing is to follow it. */
    private var box = IntSize.Zero

    /**
     * The frame's size in a box [width] by [height], as the fit lays it out, or where it is held between Fit and Fill;
     * the whole box while it is unknown.
     */
    fun laidOut(width: Int, height: Int): IntSize {
        val box = IntSize(width, height)
        this.box = box
        if (zoom == null || !zoom.isHeld) return sizeIn(box, fit)
        val fitted = sizeIn(box, PictureFit.Fit)
        val filled = sizeIn(box, PictureFit.Fill)
        val progress = zoom.progress
        return IntSize(
            lerp(fitted.width.toFloat(), filled.width.toFloat(), progress).roundToInt(),
            lerp(fitted.height.toFloat(), filled.height.toFloat(), progress).roundToInt(),
        )
    }

    /**
     * In Fit, draws the frame, laid out [frame] large, zoomed so its picture fits a [box] whole and centred. Held
     * between Fit and Fill, draws as much of that zoom as its layout has not given it yet.
     */
    fun draw(layer: GraphicsLayerScope, frame: Size, box: Size) {
        val held = zoom?.takeIf { it.isHeld }
        if (held == null && fit != PictureFit.Fit) return
        val fitted = if (held == null) frame else sizeIn(box.roundToIntSize(), PictureFit.Fit).toSize()
        val left = left.value
        val top = top.value
        val right = right.value
        val bottom = bottom.value
        val fitZoom = pictureZoom(fitted, box, right - left, bottom - top)
        val progress = held?.progress ?: 0f
        val scale = if (held == null) fitZoom else heldScale(progress, fitted.width, filledWidth(box), fitZoom)
        layer.scaleX = scale
        layer.scaleY = scale
        layer.translationX = pictureShift(fitZoom, fitted.width, left, right) * (1f - progress)
        layer.translationY = pictureShift(fitZoom, fitted.height, top, bottom) * (1f - progress)
    }

    private fun filledWidth(box: Size): Float = sizeIn(box.roundToIntSize(), PictureFit.Fill).width.toFloat()

    /** How many times as large Fill draws the picture as Fit does; 1 until the frame and its box are known. */
    fun reach(): Float {
        if (frame.width <= 0f || frame.height <= 0f || box == IntSize.Zero) return 1f
        val fitted = sizeIn(box, PictureFit.Fit).toSize()
        val fitZoom = pictureZoom(fitted, box.toSize(), right.value - left.value, bottom.value - top.value)
        return sizeIn(box, PictureFit.Fill).width / (fitted.width * fitZoom)
    }

    /** The frame's size in [box] as [fit] lays it out; the whole box while the frame is unknown. */
    private fun sizeIn(box: IntSize, fit: PictureFit): IntSize {
        if (frame.width <= 0f || frame.height <= 0f) return box
        val scale = fit.contentScale().computeScaleFactor(frame, box.toSize())
        return IntSize((frame.width * scale.scaleX).roundToInt(), (frame.height * scale.scaleY).roundToInt())
    }
}

/**
 * The placement of a [frame] laid out by [fit] with its picture in [area] ([PictureArea.Whole] while that is unknown),
 * easing to a new area on [motion]; held between Fit and Fill by [zoom] while it holds it.
 */
@Composable
internal fun rememberFramePlacement(
    frame: Size,
    area: PictureArea?,
    fit: PictureFit,
    motion: AnimationSpec<Float>,
    zoom: PictureZoom? = null,
): FramePlacement {
    val target = area ?: PictureArea.Whole
    val left = animateFloatAsState(target.left, motion, label = "pictureLeft")
    val top = animateFloatAsState(target.top, motion, label = "pictureTop")
    val right = animateFloatAsState(target.right, motion, label = "pictureRight")
    val bottom = animateFloatAsState(target.bottom, motion, label = "pictureBottom")
    val placement = remember(frame, fit, zoom) { FramePlacement(frame, fit, left, top, right, bottom, zoom) }
    SideEffect { zoom?.placement = placement }
    return placement
}

/**
 * Lays its content out as [placement] puts the frame: as large as the fit makes it, centred in the box this is given,
 * and drawn zoomed by its layer.
 */
internal fun Modifier.placedAs(placement: FramePlacement): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val frame = placement.laidOut(width, height)
    val placeable = measurable.measure(Constraints.fixed(frame.width, frame.height))
    val box = Size(width.toFloat(), height.toFloat())
    val laidOut = Size(frame.width.toFloat(), frame.height.toFloat())
    layout(width, height) {
        placeable.placeWithLayer((width - frame.width) / 2, (height - frame.height) / 2) {
            placement.draw(this, laidOut, box)
        }
    }
}

/**
 * [content], a video frame [frame] large (its size with its pixels' shape, in any unit), drawn in this box as
 * [PlayerSurface] draws the video: laid out by [fit], and in Fit with its picture, the part of it that [area] says
 * ([PlayerController.pictureArea]), fitted whole and centred, so the bars in the file go past the box's edges; easing
 * to a new area on [motion], and held between Fit and Fill while [zoom] holds it. [content] fills the frame. For
 * previews and screenshots of a player's screen.
 */
@Composable
public fun FittedFrame(
    frame: Size,
    area: PictureArea?,
    fit: PictureFit,
    modifier: Modifier = Modifier,
    motion: AnimationSpec<Float> = snap(),
    zoom: PictureZoom? = null,
    content: @Composable () -> Unit,
) {
    val placement = rememberFramePlacement(frame, area, fit, motion, zoom)
    Box(modifier) { Box(Modifier.fillMaxSize().placedAs(placement)) { content() } }
}
