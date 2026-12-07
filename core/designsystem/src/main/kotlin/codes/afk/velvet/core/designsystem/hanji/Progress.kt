package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlin.math.abs

private val BarHeight = 4.dp

/**
 * Hanji's progress bar (`.vv-prog`): 4 dp, fully round, the accent's fill over a track of the ink at 12 % (over a
 * picture, [onPicture], the words' ink at 24 %). [progress] (0 to 1) is read while drawing, so playback moving it
 * recomposes nothing. Give it its width with [modifier].
 */
@Composable
public fun ProgressBar(progress: () -> Float, modifier: Modifier = Modifier, onPicture: Boolean = false) {
    val colors = VelvetTheme.colors
    val track = if (onPicture) colors.trackOnPicture else colors.track
    val fill = colors.accent
    Spacer(
        modifier.height(BarHeight).drawBehind {
            val corner = CornerRadius(size.height / 2f)
            drawRoundRect(track, cornerRadius = corner)
            val width = size.width * progress().coerceIn(0f, 1f)
            if (width > 0f) drawRoundRect(fill, size = Size(width, size.height), cornerRadius = corner)
        }
    )
}

private val Dot = 6.dp
private val DotGap = 10.dp
private val ActiveDot = 20.dp

/**
 * A hero's page dots (`.vv-dots`): [count] dots of 6 dp, 10 apart, in the words' ink at 34 %, the one at [position]
 * stretched to 20 dp in the accent. [position] is read while drawing (the pager's page plus its offset), so a swipe
 * moves the stretch with the finger and nothing recomposes.
 */
@Composable
public fun PageDots(count: Int, position: () -> Float, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val rest = colors.dot
    val active = colors.accent
    Spacer(
        modifier.width(Dot * count + DotGap * (count - 1) + (ActiveDot - Dot)).height(Dot).drawBehind {
            val dot = Dot.toPx()
            val gap = DotGap.toPx()
            val stretch = (ActiveDot - Dot).toPx()
            val at = position()
            var x = 0f
            repeat(count) { index ->
                val near = (1f - abs(at - index)).coerceIn(0f, 1f)
                val width = dot + stretch * near
                drawRoundRect(lerp(rest, active, near), Offset(x, 0f), Size(width, dot), CornerRadius(dot / 2f))
                x += width + gap
            }
        }
    )
}
