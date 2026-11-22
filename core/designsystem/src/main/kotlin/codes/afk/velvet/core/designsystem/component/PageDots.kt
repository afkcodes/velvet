package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import kotlin.math.abs

private val Dot = 6.dp
private val Gap = 6.dp
private val Stretch = 16.dp
private val ActiveColor = Color.White.copy(alpha = 0.9f)

/**
 * The page dots of a hero pager: [count] dots of 6 dp on white 28 %, the one at [position] stretched to 22 dp and
 * white. [position] is read while drawing (pass the pager's current page plus its offset), so a swipe moves the stretch
 * with the finger and nothing recomposes.
 */
@Composable
public fun PageDots(count: Int, position: () -> Float, modifier: Modifier = Modifier) {
    val total = Dot * count + Gap * (count - 1) + Stretch
    Canvas(modifier.width(total).height(Dot)) {
        val dot = Dot.toPx()
        val gap = Gap.toPx()
        val stretch = Stretch.toPx()
        val at = position()
        var x = 0f
        repeat(count) { index ->
            val near = (1f - abs(at - index)).coerceIn(0f, 1f)
            val width = dot + stretch * near
            val color = androidx.compose.ui.graphics.lerp(VelvetColors.track, ActiveColor, near)
            drawRoundRect(color, Offset(x, 0f), Size(width, dot), CornerRadius(dot / 2f))
            x += width + gap
        }
    }
}
