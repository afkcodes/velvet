package codes.afk.velvet.core.playback

import androidx.media3.common.VideoSize

/** Width over height of the picture as it is shown, its pixels' own shape applied; null while the size is unknown. */
internal fun VideoSize.displayAspect(): Float? =
    if (width == 0 || height == 0) null else width * pixelWidthHeightRatio / height
