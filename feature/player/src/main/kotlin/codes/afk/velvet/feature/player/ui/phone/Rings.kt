package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors

private const val FULL = 360f
private const val TOP = -90f

/** The track under a ring's arc: Bone at 22 %. */
private val RingTrack = VelvetColors.fg.copy(alpha = .22f)

/**
 * A ring of the mock: a circle of [radius] stroked [stroke] wide, round at its ends, filling clockwise from the top
 * over a faint [track] (none where the mock has none). The mock draws each in an SVG whose view box is the circle and
 * its stroke, stretched to the box it sits in; these are the sizes it ends up drawn at.
 */
@Immutable
internal class RingSpec(val radius: Dp, val stroke: Dp, val track: Color?) {
    companion object {
        /** The start's ring: `ring(p, 23, 3)` in 52 dp. */
        val Start = RingSpec((23f * 52f / 49f).dp, (3f * 52f / 49f).dp, RingTrack)

        /** The buffer's ring: `ring(p, 26, 3)` in 56 dp, 10 inside its 76 dp glass. */
        val Buffer = RingSpec((26f * 56f / 55f).dp, (3f * 56f / 55f).dp, RingTrack)

        /** The lock's ring as it is held: radius 17, stroke 2, no track, 3 dp round the 32 dp lock. */
        val Lock = RingSpec(17.dp, 2.dp, null)
    }
}

/**
 * Draws [spec] centred in this box, [fraction] of it filled. [fraction] is read while drawing, so a ring that moves
 * redraws without recomposing.
 */
internal fun Modifier.ring(spec: RingSpec, fraction: () -> Float): Modifier = drawWithCache {
    val width = spec.stroke.toPx()
    val radius = spec.radius.toPx()
    val track = Stroke(width)
    val arc = Stroke(width, cap = StrokeCap.Round)
    val topLeft = Offset(size.center.x - radius, size.center.y - radius)
    val box = Size(radius * 2f, radius * 2f)
    onDrawBehind {
        spec.track?.let { drawCircle(it, radius, center, style = track) }
        val sweep = FULL * fraction().coerceIn(0f, 1f)
        if (sweep > 0f) drawArc(VelvetColors.fg, TOP, sweep, false, topLeft, box, style = arc)
    }
}
