package codes.afk.velvet.core.playback

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import codes.afk.velvet.core.model.PictureFit
import kotlin.math.min

private const val SCOPE = 2.39f
private const val WIDE = 16f / 9f
private val Unscaled = ScaleFactor(1f, 1f)

/** How [PictureFit] lays the picture on the screen, as the surface's content scale. */
internal fun PictureFit.contentScale(): ContentScale =
    when (this) {
        PictureFit.Fit -> ContentScale.Fit
        PictureFit.Fill -> ContentScale.Crop
        PictureFit.Crop239 -> ScopeCrop
        PictureFit.Stretch169 -> Stretch169
        PictureFit.Original -> ContentScale.None
    }

/**
 * Crop to 2.39:1: a scope film mastered inside a taller frame has bars in the file itself. Its picture is the middle of
 * the frame, 2.39 times as wide as it is tall; that part is fitted whole to the screen, and the file's bars go past the
 * screen's edges. A frame that is already as wide is simply fitted.
 */
internal object ScopeCrop : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        if (srcSize.width <= 0f || srcSize.height <= 0f) return Unscaled
        val picture = min(srcSize.height, srcSize.width / SCOPE)
        val scale = min(dstSize.width / srcSize.width, dstSize.height / picture)
        return ScaleFactor(scale, scale)
    }
}

/** Stretch to 16:9: the picture drawn into the largest 16:9 box the screen holds, whatever its own shape. */
internal object Stretch169 : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        if (srcSize.width <= 0f || srcSize.height <= 0f) return Unscaled
        val width = min(dstSize.width, dstSize.height * WIDE)
        return ScaleFactor(width / srcSize.width, width / WIDE / srcSize.height)
    }
}
