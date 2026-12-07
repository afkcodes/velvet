package codes.afk.velvet.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/**
 * Uta's spinner: one turn in 850 ms, linear; three quarters of a ring from twelve o'clock; a stroke a tenth as wide.
 */
internal const val SPINNER_PERIOD_MS: Int = 850
internal const val SPINNER_START_DEGREES: Float = -90f
internal const val SPINNER_SWEEP_DEGREES: Float = 270f
private const val STROKE_RATIO: Float = .1f
private const val FULL_TURN: Float = 360f

/**
 * The one sign of waiting (Uta's): a three-quarter ring turning once in 850 ms, at a steady speed (an eased turn reads
 * as a stutter). It takes the place of the glyph it stands for, at its [size]. It never recomposes while it turns: the
 * angle is read while drawing, on a layer of its own. It says nothing to a screen reader; the control it is in does.
 */
@Composable
public fun Spinner(modifier: Modifier = Modifier, size: Dp = 20.dp, color: Color = VelvetColors.fg) {
    val angle = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        angle.animateTo(1f, infiniteRepeatable(tween(SPINNER_PERIOD_MS, easing = LinearEasing)))
    }
    Spacer(
        modifier
            .size(size)
            .clearAndSetSemantics {}
            .graphicsLayer()
            .drawBehind {
                val stroke = size.toPx() * STROKE_RATIO
                val inset = stroke / 2f
                rotate(angle.value * FULL_TURN) {
                    drawArc(
                        color = color,
                        startAngle = SPINNER_START_DEGREES,
                        sweepAngle = SPINNER_SWEEP_DEGREES,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(this.size.width - stroke, this.size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
    )
}
