package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme

private const val FULL = 360f
private const val TOP = -90f

/** The track under a ring's arc: the words' ink at 22 %. */
private const val TRACK_ALPHA = .22f

/** The buffer's ring is drawn this share of its disc across, 3 wide (the mock's `ring(p, 26, 3)` in 76). */
private const val BUFFER_SHARE = 26f / 76f
private val BufferStroke = 3.dp

/**
 * A ring: a circle of [radius] stroked [stroke] wide, round at its ends, filling clockwise from the top in the accent
 * (it shows progress) over a faint track where it has one ([track]).
 */
@Immutable
internal class RingSpec(val radius: Dp, val stroke: Dp, val track: Boolean) {
    companion object {
        /** The start's ring: `ring(p, 23, 3)` in 52 dp. */
        val Start = RingSpec((23f * 52f / 49f).dp, (3f * 52f / 49f).dp, track = true)

        /** The lock's ring as it is held: radius 17, stroke 2, no track, 3 dp round the 32 dp lock. */
        val Lock = RingSpec(17.dp, 2.dp, track = false)

        /** The buffer's ring inside its disc [size] across. */
        fun buffer(size: Dp): RingSpec = RingSpec(size * BUFFER_SHARE, BufferStroke, track = true)
    }
}

/**
 * Draws [spec] centred in this box in [colors] (the accent's arc over the words' ink at 22 %), [fraction] of it filled.
 * [fraction] is read while drawing, so a ring that moves redraws without recomposing.
 */
internal fun Modifier.ring(spec: RingSpec, colors: VelvetColorScheme, fraction: () -> Float): Modifier = drawWithCache {
    val width = spec.stroke.toPx()
    val radius = spec.radius.toPx()
    val track = Stroke(width)
    val arc = Stroke(width, cap = StrokeCap.Round)
    val topLeft = Offset(size.center.x - radius, size.center.y - radius)
    val box = Size(radius * 2f, radius * 2f)
    val trackInk = colors.onScrim.copy(alpha = TRACK_ALPHA)
    onDrawBehind {
        if (spec.track) drawCircle(trackInk, radius, center, style = track)
        val sweep = FULL * fraction().coerceIn(0f, 1f)
        if (sweep > 0f) drawArc(colors.accent, TOP, sweep, false, topLeft, box, style = arc)
    }
}
