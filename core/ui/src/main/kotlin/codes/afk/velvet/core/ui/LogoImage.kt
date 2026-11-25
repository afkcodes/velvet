package codes.afk.velvet.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/** A dark logo drawn as a light silhouette: its shape (the alpha) stays, every colour becomes near-white. */
private val LightSilhouette = ColorFilter.tint(VelvetColors.fg, BlendMode.SrcIn)

/**
 * A title's logo, fitted into [width] by [height] and anchored at the bottom left, so the box can be larger than the
 * logo without the logo drifting. When [isDark] is set (see `ArtworkAnalysis.isDarkLogo`: mean luminance under 0.33)
 * the logo is drawn as a light silhouette, or it would vanish on the graphite page and under a dark shade.
 * [contentDescription] is the title. A title with no logo ([url] null), or whose logo could not be loaded, shows [name]
 * in its place, in the caller's style; while the picture loads, the box keeps its size and the name does not show.
 */
@Composable
public fun LogoImage(
    url: String?,
    isDark: Boolean,
    contentDescription: String?,
    width: Dp,
    height: Dp,
    name: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    arrives: Boolean = false,
) {
    val painter = url?.let { rememberLogoArtwork(it, width, height, arrives = arrives) }
    if (painter == null || painter.isMissing()) {
        Box(modifier) { name() }
    } else {
        val filter = remember(isDark) { if (isDark) LightSilhouette else null }
        Image(
            painter,
            contentDescription = contentDescription,
            modifier = modifier.size(width, height),
            alignment = Alignment.BottomStart,
            contentScale = ContentScale.Fit,
            colorFilter = filter,
        )
    }
}
