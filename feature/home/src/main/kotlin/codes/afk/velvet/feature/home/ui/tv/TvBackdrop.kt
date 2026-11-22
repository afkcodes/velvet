package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.fog.FogGlass
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.ArtworkDecoding
import codes.afk.velvet.core.ui.rememberArtwork

/** The backdrop is 74% of the screen's width and 16:9, at its top right (the prototype's `.bd img`). */
private const val BACKDROP_WIDTH = 0.74f
private const val BACKDROP_RATIO = 16f / 9f

/** The picture is gone from its left edge to 42% of its width, and from 48% of its height to the bottom. */
private const val FADE_IN_UNTIL = 0.42f
private const val FADE_OUT_FROM = 0.48f
private const val FADE_OUT_TO = 0.98f

private val FogSize = 760.dp to 460.dp
private const val SPILL_DEEP_ALPHA = 0.7f
private const val SPILL_TINT_ALPHA = 0.16f

/**
 * The one lit place on Home: the title's backdrop at the top right, fading into black on its left and bottom; the
 * title's colours spilling onto the black around it; and a fog of the same picture behind the hero text. The picture
 * cross-fades when it changes. With no [url] there is nothing here: black.
 */
@Composable
internal fun TvBackdrop(url: String?, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize().then(if (url != null) Modifier.spill() else Modifier)) {
        val width = maxWidth * BACKDROP_WIDTH
        Crossfade(
            url,
            animationSpec = tween(VelvetMotion.TintMillis, easing = VelvetMotion.standardEasing),
            label = "backdrop",
        ) { current ->
            if (current != null) {
                val painter = rememberArtwork(current, width, width / BACKDROP_RATIO, ArtworkDecoding.Backdrop)
                Box(Modifier.fillMaxSize()) {
                    Image(
                        painter,
                        contentDescription = null,
                        modifier = Modifier.align(Alignment.TopEnd).size(width, width / BACKDROP_RATIO).fadedEdges(),
                        contentScale = ContentScale.Crop,
                    )
                    FogGlass(painter, Modifier.align(Alignment.TopStart).size(FogSize.first, FogSize.second))
                }
            }
        }
    }
}

/** Fades the left and the bottom of the picture to nothing: black, not a panel, is what surrounds it. */
private fun Modifier.fadedEdges(): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}
    .drawWithCache {
        val left = Brush.horizontalGradient(0f to Color.Transparent, FADE_IN_UNTIL to Color.Black, 1f to Color.Black)
        val bottom =
            Brush.verticalGradient(
                FADE_OUT_FROM to Color.Black,
                FADE_OUT_TO to Color.Transparent,
                1f to Color.Transparent,
            )
        onDrawWithContent {
            drawContent()
            drawRect(left, blendMode = BlendMode.DstIn)
            drawRect(bottom, blendMode = BlendMode.DstIn)
        }
    }

/** The title's colours on the black: its deep colour behind the hero text, its tint over the picture's middle. */
@Composable
private fun Modifier.spill(): Modifier {
    val tint = VelvetTheme.tint
    return drawWithCache {
        val deep =
            Brush.radialGradient(
                0f to tint.deep.copy(alpha = SPILL_DEEP_ALPHA),
                1f to Color.Transparent,
                center = Offset(size.width * 0.30f, size.height * 0.34f),
                radius = size.width * 0.40f,
            )
        val light =
            Brush.radialGradient(
                0f to tint.tint.copy(alpha = SPILL_TINT_ALPHA),
                1f to Color.Transparent,
                center = Offset(size.width * 0.62f, size.height * 0.30f),
                radius = size.width * 0.58f,
            )
        onDrawBehind {
            drawRect(deep)
            drawRect(light)
        }
    }
}
