package codes.afk.velvet.core.ui

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.blurRadiusFor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import kotlin.math.min
import kotlin.math.roundToInt

private val Silhouette = ColorFilter.tint(VelvetColors.silhouette, BlendMode.SrcIn)

// `drop-shadow(0 4px 14px rgba(0,0,0,.35))`: a CSS shadow's blur is twice its standard deviation.
private val ShadowDrop = 4.dp
private val ShadowSigma = 7.dp
private val ShadowRoom = 21.dp
private val ShadowTint = ColorFilter.tint(Color.Black.copy(alpha = .35f), BlendMode.SrcIn)

/**
 * A hero's title logo, as large as fits in [maxWidth] by [maxHeight] at its own shape and no larger (the mock's
 * `max-width: 240px; max-height: 84px; object-fit: contain`), with a soft shadow under it. A dark logo ([isDark], see
 * `ArtworkAnalysis.isDarkLogo`) is drawn as a white silhouette. Until the picture arrives it takes the whole box.
 * [contentDescription] is the title. A title with no logo ([url] null), or whose logo could not be loaded, shows [name]
 * in its place, in the caller's style; while the picture loads, the name does not show. A page that waits on the logo's
 * shape (where its words stand) makes [painter] itself with [rememberHeroLogo] and asks it whether it has settled.
 */
@Composable
public fun HeroLogo(
    url: String?,
    isDark: Boolean,
    contentDescription: String?,
    maxWidth: Dp,
    maxHeight: Dp,
    name: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    painter: Painter? = url?.let { rememberHeroLogo(it, maxWidth, maxHeight) },
) {
    if (painter == null || painter.isMissing()) {
        Box(modifier) { name() }
    } else {
        val filter = remember(isDark) { if (isDark) Silhouette else null }
        Box(modifier.fitted(painter, maxWidth, maxHeight)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) LogoShadow(painter)
            Image(
                painter,
                contentDescription,
                Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                colorFilter = filter,
            )
        }
    }
}

/** The picture of a hero's logo at [url], as [HeroLogo] draws it in a box of [maxWidth] by [maxHeight]. */
@Composable
public fun rememberHeroLogo(url: String, maxWidth: Dp, maxHeight: Dp): Painter =
    rememberLogoArtwork(url, maxWidth, maxHeight, arrives = true)

/** Sized to the picture's own shape fitted into the box, read while measuring: nothing recomposes when it arrives. */
private fun Modifier.fitted(painter: Painter, maxWidth: Dp, maxHeight: Dp): Modifier = layout { measurable, _ ->
    val box = Size(maxWidth.toPx(), maxHeight.toPx())
    val own = painter.intrinsicSize
    val scale =
        if (own.isUnspecified() || own.width <= 0f || own.height <= 0f) 0f
        else min(box.width / own.width, box.height / own.height)
    val width = if (scale > 0f) (own.width * scale).roundToInt() else box.width.roundToInt()
    val height = if (scale > 0f) (own.height * scale).roundToInt() else box.height.roundToInt()
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(width, height) { placeable.place(0, 0) }
}

private fun Size.isUnspecified(): Boolean = this == Size.Unspecified

/** The logo again in black at 35 %, 4 dp lower and blurred, in a layer wide enough that the blur is not cut off. */
@Composable
private fun LogoShadow(painter: Painter) {
    Box(
        Modifier.layout { measurable, constraints ->
                val room = ShadowRoom.roundToPx()
                val placeable =
                    measurable.measure(
                        Constraints.fixed(constraints.maxWidth + 2 * room, constraints.maxHeight + 2 * room)
                    )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(-room, -room + ShadowDrop.roundToPx())
                }
            }
            .graphicsLayer {
                val radius = blurRadiusFor(ShadowSigma.toPx())
                renderEffect = BlurEffect(radius, radius, TileMode.Decal)
            }
            .padding(ShadowRoom)
    ) {
        Image(painter, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, colorFilter = ShadowTint)
    }
}
