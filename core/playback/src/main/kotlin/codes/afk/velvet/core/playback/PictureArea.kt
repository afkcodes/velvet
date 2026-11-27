package codes.afk.velvet.core.playback

import androidx.compose.ui.geometry.Size
import kotlin.math.max
import kotlin.math.min

/**
 * The part of a video's frame its picture fills, as fractions of the frame's width ([left], [right]) and height ([top],
 * [bottom]) from its top left corner. A film encoded with black bars in its frame has a smaller one: a 2.39:1 film
 * stored at 16:9 fills about (0, .13) to (1, .87), a 4:3 one pillarboxed at 16:9 about (.125, 0) to (.875, 1). A frame
 * with no bars is [Whole].
 */
public data class PictureArea(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    /** Its share of the frame's width. */
    val width: Float
        get() = right - left

    /** Its share of the frame's height. */
    val height: Float
        get() = bottom - top

    public companion object {
        /** A frame with no bars: the picture is all of it. */
        public val Whole: PictureArea = PictureArea(0f, 0f, 1f, 1f)
    }
}

/**
 * How many times larger than its fit a frame [frame] large in a [box] is drawn so that its picture (a share
 * [pictureWidth] of its width and [pictureHeight] of its height) is the largest that still fits the box whole: the bars
 * in the file go past the box's edges and the picture never does. Never smaller than the fit, so a frame with no bars,
 * or whose picture is already as wide (or as tall) as the box, stays as it is.
 */
internal fun pictureZoom(frame: Size, box: Size, pictureWidth: Float, pictureHeight: Float): Float {
    val wide = frame.width * pictureWidth
    val tall = frame.height * pictureHeight
    if (wide <= 0f || tall <= 0f) return 1f
    return max(1f, min(box.width / wide, box.height / tall))
}

/**
 * How far a frame drawn [extent] long, zoomed [zoom] times about its centre, moves along that side so that its picture
 * (from [low] to [high], fractions of that side) is centred where the frame's centre was.
 */
internal fun pictureShift(zoom: Float, extent: Float, low: Float, high: Float): Float =
    zoom * (HALF - (low + high) * HALF) * extent

private const val HALF = .5f
