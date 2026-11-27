package codes.afk.velvet.core.playback

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import codes.afk.velvet.core.model.PictureFit
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Where [PlayerSurface] lays the picture out: the size of its frame and of the window, in the window's pixels, and the
 * viewer's fit. Written by the surface as it is laid out and read by the stats, both on the main thread.
 */
internal class PictureLayout {
    var frame: IntSize = IntSize.Zero
    var window: IntSize = IntSize.Zero
    var fit: PictureFit = PictureFit.Fit
}

/**
 * The size a picture of [videoWidth] by [videoHeight] pixels of [pixelRatio] is drawn at, as the surface lays it out
 * ([FramePlacement] in [PictureLayout.frame]), in the screen's own pixels: a television showing a 1080p window on a
 * 2160p display mode draws the window at twice its size, and the picture with it. When bars in the frame leave the
 * picture only [area] of it, the picture is that part, and in Fit it is drawn larger to take the bars off the screen.
 * Null until the frame is laid out and the size known.
 */
internal fun shownPicture(
    videoWidth: Int,
    videoHeight: Int,
    pixelRatio: Float,
    layout: PictureLayout,
    mode: DisplayModeInfo?,
    area: PictureArea? = null,
): ShownPicture? {
    if (videoWidth <= 0 || videoHeight <= 0 || layout.frame == IntSize.Zero) return null
    val source = Size(videoWidth * pixelRatio, videoHeight.toFloat())
    val box = layout.frame.toSize()
    val scale = layout.fit.contentScale().computeScaleFactor(source, box)
    val drawn = Size(source.width * scale.scaleX, source.height * scale.scaleY)
    val picture = area ?: PictureArea.Whole
    val zoom = if (layout.fit == PictureFit.Fit) pictureZoom(drawn, box, picture.width, picture.height) else 1f
    val windowLong = max(layout.window.width, layout.window.height)
    val panel = mode?.let { max(it.widthPx, it.heightPx) }
    val toPanel = if (panel != null && windowLong > 0) panel.toFloat() / windowLong else 1f
    return ShownPicture(
        widthPx = (drawn.width * picture.width * zoom * toPanel).roundToInt(),
        heightPx = (drawn.height * picture.height * zoom * toPanel).roundToInt(),
        fit = layout.fit,
        barsRemoved = zoom >= BARS_REMOVED_ZOOM,
    )
}

/**
 * A zoom this much past the fit is bars taken off the screen. A bar is 2 % of the frame at least ([BarMeter]), so a
 * real zoom is more than this; anything less is a pixel of rounding.
 */
private const val BARS_REMOVED_ZOOM = 1.01f
