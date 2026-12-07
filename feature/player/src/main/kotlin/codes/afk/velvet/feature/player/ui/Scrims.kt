package codes.afk.velvet.feature.player.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// The mocks' scrims: only mood, every control carries its own dark. The top .5 to .22 at 55 % to clear, over 22 % of
// the screen on TV and 24 % on the phone; the foot .34 to clear, over 18 % and 20 %.
private const val TOP_ALPHA = .5f
private const val TOP_MIDDLE_ALPHA = .22f
private const val TOP_MIDDLE = .55f
private const val FOOT_ALPHA = .34f
private const val TV_TOP = .22f
private const val TV_FOOT = .18f
private const val PHONE_TOP = .24f
private const val PHONE_FOOT = .2f

/**
 * The light scrims under the controls on [formFactor]: a faint edge at the top and, with [foot], at the foot, each one
 * pass over only the part of the screen it darkens, the film between them as it is.
 */
@Composable
internal fun PlayerScrims(formFactor: FormFactor, foot: Boolean, modifier: Modifier = Modifier) {
    val scrim = VelvetTheme.colors.scrim
    val tv = formFactor == FormFactor.Tv
    Spacer(
        modifier.fillMaxSize().drawWithCache {
            val top = size.height * (if (tv) TV_TOP else PHONE_TOP)
            val bottom = size.height * (if (tv) TV_FOOT else PHONE_FOOT)
            val down =
                Brush.verticalGradient(
                    0f to scrim.copy(alpha = TOP_ALPHA),
                    TOP_MIDDLE to scrim.copy(alpha = TOP_MIDDLE_ALPHA),
                    1f to Color.Transparent,
                    endY = top,
                )
            val up =
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to scrim.copy(alpha = FOOT_ALPHA),
                    startY = size.height - bottom,
                    endY = size.height,
                )
            onDrawBehind {
                drawRect(down, size = Size(size.width, top))
                if (foot) drawRect(up, Offset(0f, size.height - bottom), Size(size.width, bottom))
            }
        }
    )
}

/**
 * Drawn at [shown] (0 to 1, read while drawing) with no offscreen buffer: each part takes the alpha as it is drawn, so
 * a fade over the film costs a pass of nothing more than what is faded.
 */
internal fun Modifier.fading(shown: () -> Float): Modifier = graphicsLayer {
    alpha = shown().coerceIn(0f, 1f)
    compositingStrategy = CompositingStrategy.ModulateAlpha
}
