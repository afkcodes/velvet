package codes.afk.velvet.core.designsystem.component

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.blurRadiusFor
import kotlin.math.ceil

/** The picture is laid out at this share of its size and blurred there: the blur is a small layer's pass. */
private const val SMALL = .125f

/**
 * Art blurred into light (the player's start screen: `blur(40px) saturate(1.2) brightness(.42)`, reaching [bleed] past
 * each edge so the blur has no dark rim). The picture is laid out at an eighth of its size, blurred there, toned and
 * stretched back up, so the blur costs one small layer and nothing while it stands still. [painter] should be decoded
 * about that small too. Below Android 12 there is no blur: the small picture stretched stands for it.
 */
@Composable
public fun SoftArt(
    painter: Painter,
    modifier: Modifier = Modifier,
    blur: Dp = 40.dp,
    saturation: Float = 1.2f,
    brightness: Float = .42f,
    bleed: Dp = 40.dp,
) {
    val tone = remember(saturation, brightness) { ColorFilter.colorMatrix(tone(saturation, brightness)) }
    Box(modifier.clipToBounds()) {
        Image(
            painter,
            contentDescription = null,
            modifier = Modifier.smallThenStretched(blur, bleed),
            contentScale = ContentScale.Crop,
            colorFilter = tone,
        )
    }
}

/** CSS's `saturate(s) brightness(b)`: the saturation matrix with each colour channel then scaled by [brightness]. */
private fun tone(saturation: Float, brightness: Float): ColorMatrix {
    val matrix = ColorMatrix().apply { setToSaturation(saturation) }
    val scale = ColorMatrix().apply { setToScale(brightness, brightness, brightness, 1f) }
    matrix.timesAssign(scale)
    return matrix
}

private fun Modifier.smallThenStretched(blur: Dp, bleed: Dp): Modifier = layout { measurable, constraints ->
    val edge = bleed.roundToPx()
    val width = constraints.maxWidth + 2 * edge
    val height = constraints.maxHeight + 2 * edge
    val small = measurable.measure(Constraints.fixed(ceil(width * SMALL).toInt(), ceil(height * SMALL).toInt()))
    val sigma = blur.toPx() * SMALL
    layout(constraints.maxWidth, constraints.maxHeight) {
        small.placeWithLayer(-edge, -edge) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = width / small.width.toFloat()
            scaleY = height / small.height.toFloat()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val radius = blurRadiusFor(sigma)
                renderEffect =
                    RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP).asComposeRenderEffect()
            }
        }
    }
}
