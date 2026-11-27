package codes.afk.velvet.core.playback

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import codes.afk.velvet.core.model.PictureFit
import kotlin.math.roundToInt

/**
 * Where a video frame stands in the box it is drawn in: [frame] (its size with its pixels' shape) laid out as [fit]
 * says, and in Fit drawn larger so that its picture ([PictureArea], eased through [left], [top], [right] and [bottom]
 * as it changes) is the part fitted whole, centred. The easing is read only while drawing, in the frame's layer:
 * nothing is laid out or recomposed again while it moves.
 */
@Stable
internal class FramePlacement(
    val frame: Size,
    val fit: PictureFit,
    private val left: State<Float>,
    private val top: State<Float>,
    private val right: State<Float>,
    private val bottom: State<Float>,
) {
    /** The frame's size in a box [width] by [height], as the fit lays it out; the whole box while it is unknown. */
    fun laidOut(width: Int, height: Int): IntSize {
        if (frame.width <= 0f || frame.height <= 0f) return IntSize(width, height)
        val scale = fit.contentScale().computeScaleFactor(frame, Size(width.toFloat(), height.toFloat()))
        return IntSize((frame.width * scale.scaleX).roundToInt(), (frame.height * scale.scaleY).roundToInt())
    }

    /** In Fit, draws the frame, laid out [frame] large, zoomed so its picture fits a [box] whole and centred. */
    fun zoom(layer: GraphicsLayerScope, frame: Size, box: Size) {
        if (fit != PictureFit.Fit) return
        val left = left.value
        val top = top.value
        val right = right.value
        val bottom = bottom.value
        val zoom = pictureZoom(frame, box, right - left, bottom - top)
        layer.scaleX = zoom
        layer.scaleY = zoom
        layer.translationX = pictureShift(zoom, frame.width, left, right)
        layer.translationY = pictureShift(zoom, frame.height, top, bottom)
    }
}

/**
 * The placement of a [frame] laid out by [fit] with its picture in [area] ([PictureArea.Whole] while that is unknown),
 * easing to a new area on [motion].
 */
@Composable
internal fun rememberFramePlacement(
    frame: Size,
    area: PictureArea?,
    fit: PictureFit,
    motion: AnimationSpec<Float>,
): FramePlacement {
    val target = area ?: PictureArea.Whole
    val left = animateFloatAsState(target.left, motion, label = "pictureLeft")
    val top = animateFloatAsState(target.top, motion, label = "pictureTop")
    val right = animateFloatAsState(target.right, motion, label = "pictureRight")
    val bottom = animateFloatAsState(target.bottom, motion, label = "pictureBottom")
    return remember(frame, fit) { FramePlacement(frame, fit, left, top, right, bottom) }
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
            placement.zoom(this, laidOut, box)
        }
    }
}

/**
 * [content], a video frame [frame] large (its size with its pixels' shape, in any unit), drawn in this box as
 * [PlayerSurface] draws the video: laid out by [fit], and in Fit with its picture, the part of it that [area] says
 * ([PlayerController.pictureArea]), fitted whole and centred, so the bars in the file go past the box's edges; easing
 * to a new area on [motion]. [content] fills the frame. For previews and screenshots of a player's screen.
 */
@Composable
public fun FittedFrame(
    frame: Size,
    area: PictureArea?,
    fit: PictureFit,
    modifier: Modifier = Modifier,
    motion: AnimationSpec<Float> = snap(),
    content: @Composable () -> Unit,
) {
    val placement = rememberFramePlacement(frame, area, fit, motion)
    Box(modifier) { Box(Modifier.fillMaxSize().placedAs(placement)) { content() } }
}
