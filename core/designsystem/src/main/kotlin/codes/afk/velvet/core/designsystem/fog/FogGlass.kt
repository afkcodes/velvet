package codes.afk.velvet.core.designsystem.fog

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The cloud: where its centre is and how far it reaches, as fractions of the box (the prototype's `.fog` mask). */
private const val CENTER_X = 0.24f
private const val CENTER_Y = 0.40f
private const val RADIUS_X = 0.62f
private const val RADIUS_Y = 0.56f

/** Fully frosted up to 40% of the way out, gone at 80%. */
private const val OPAQUE_UNTIL = 0.4f
private const val GONE_AT = 0.8f

private const val COVER = 3f

/** A touch of black over the frosted artwork, on top of the brightness drop. */
private const val FOG_BLACK_ALPHA = 0.14f

/** The frosted look: saturation up 20%, brightness down 20%. */
internal val FogTone =
    ColorFilter.colorMatrix(
        ColorMatrix().apply {
            setToSaturation(1.2f)
            this *= ColorMatrix().apply { setToScale(0.8f, 0.8f, 0.8f, 1f) }
        }
    )

/**
 * Fog glass: a frosted cloud of the title's own [artwork] that dissolves into the picture around it, so text and
 * controls laid over a backdrop stay readable without a panel or an edge. Place it over the part of the backdrop where
 * the [content] sits, and give it the artwork and [alignment] the backdrop is drawn with.
 *
 * On Android 12 and above the copy of the artwork is blurred live (`Modifier.blur`, radius [blur]). On Android 11 and
 * below (Fire OS has no `RenderEffect`) it is a copy downscaled to a few dozen pixels and scaled up smoothly, which
 * looks the same at this strength. Use it only where something sits behind text or controls; never on cards or lists.
 */
@Composable
public fun FogGlass(
    artwork: Painter,
    modifier: Modifier = Modifier,
    blur: Dp = 15.dp,
    alignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit = {},
) {
    FogGlassRenderer(artwork, blur, alignment, Build.VERSION.SDK_INT >= Build.VERSION_CODES.S, modifier, content)
}

/** [FogGlass] with the blur technique chosen by the caller, so tests can render both on one Android version. */
@Composable
internal fun FogGlassRenderer(
    artwork: Painter,
    blur: Dp,
    alignment: Alignment,
    liveBlur: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier) {
        Box(Modifier.matchParentSize().dissolve()) {
            if (liveBlur) {
                Image(
                    artwork,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().blur(blur),
                    alignment = alignment,
                    contentScale = ContentScale.Crop,
                    colorFilter = FogTone,
                )
            } else {
                Box(Modifier.fillMaxSize().downscaledCopy(artwork, alignment))
            }
            Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(FOG_BLACK_ALPHA)) })
        }
        content()
    }
}

/** Fades everything drawn inside to nothing along the cloud's ellipse, without touching what is drawn outside it. */
private fun Modifier.dissolve(): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}
    .drawWithCache {
        val center = Offset(size.width * CENTER_X, size.height * CENTER_Y)
        val radiusX = size.width * RADIUS_X
        val brush =
            Brush.radialGradient(
                OPAQUE_UNTIL to Color.Black,
                GONE_AT to Color.Transparent,
                center = center,
                radius = radiusX,
            )
        // The gradient is a circle; squash the canvas so that it becomes the cloud's ellipse.
        val squash = (size.height * RADIUS_Y) / radiusX
        onDrawWithContent {
            drawContent()
            scale(scaleX = 1f, scaleY = squash, pivot = center) {
                // Large enough to cover the whole layer once squashed.
                val reach = COVER * size.height / squash
                drawRect(
                    brush,
                    topLeft = Offset(-size.width, center.y - reach),
                    size = Size(COVER * size.width, 2f * reach),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }
