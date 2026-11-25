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
 * ([PictureFit.contentScale] in [PictureLayout.frame]), in the screen's own pixels: a television showing a 1080p window
 * on a 2160p display mode draws the window at twice its size, and the picture with it. Null until the frame is laid out
 * and the size known.
 */
internal fun shownPicture(
    videoWidth: Int,
    videoHeight: Int,
    pixelRatio: Float,
    layout: PictureLayout,
    mode: DisplayModeInfo?,
): ShownPicture? {
    if (videoWidth <= 0 || videoHeight <= 0 || layout.frame == IntSize.Zero) return null
    val source = Size(videoWidth * pixelRatio, videoHeight.toFloat())
    val scale = layout.fit.contentScale().computeScaleFactor(source, layout.frame.toSize())
    val windowLong = max(layout.window.width, layout.window.height)
    val panel = mode?.let { max(it.widthPx, it.heightPx) }
    val toPanel = if (panel != null && windowLong > 0) panel.toFloat() / windowLong else 1f
    return ShownPicture(
        widthPx = (source.width * scale.scaleX * toPanel).roundToInt(),
        heightPx = (source.height * scale.scaleY * toPanel).roundToInt(),
        fit = layout.fit,
    )
}
