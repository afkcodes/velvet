package codes.afk.velvet.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp

/** A dark logo drawn as a white silhouette: its shape (the alpha) stays, every colour becomes white. */
private val WhiteSilhouette = ColorFilter.tint(Color.White, BlendMode.SrcIn)

/**
 * A title's logo, fitted into [width] by [height] and anchored at the bottom left, so the box can be larger than the
 * logo without the logo drifting. When [isDark] is set (see `ArtworkAnalysis.isDarkLogo`: mean luminance under 0.33)
 * the logo is drawn as a white silhouette, or it would vanish on the black ground. [contentDescription] is the title.
 */
@Composable
public fun LogoImage(
    url: String,
    isDark: Boolean,
    contentDescription: String?,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val painter = rememberArtwork(url, width, height)
    val filter = remember(isDark) { if (isDark) WhiteSilhouette else null }
    Image(
        painter,
        contentDescription = contentDescription,
        modifier = modifier.size(width, height),
        alignment = Alignment.BottomStart,
        contentScale = ContentScale.Fit,
        colorFilter = filter,
    )
}
