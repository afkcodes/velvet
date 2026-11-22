package codes.afk.velvet.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private const val QUARTER_DEGREES = 90f
private const val HALF = 0.5f
private const val SMOOTHING_ANGLE = 45f
private const val THIRD = 3f
private const val ARC_CONTROL = 4f / 3f
private const val QUARTER = 4f

/**
 * A rounded rectangle with continuous corners (a squircle): each corner eases out of the straight edge over `(1 +
 * smoothing) x radius` instead of meeting a circular arc abruptly, the shape iOS and visionOS use for buttons.
 * [smoothing] runs from 0 (a plain rounded corner) to 1 (the whole corner one continuous curve). A corner never takes
 * more than half the shorter side: on a small box the smoothing gives way first, then the radius.
 */
@Immutable
public class SquircleShape(private val radius: Dp, private val smoothing: Float = 1f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val budget = min(size.width, size.height) / 2f
        val r = min(with(density) { radius.toPx() }, budget)
        val s = smoothing.coerceIn(0f, ((budget / r) - 1f).coerceAtLeast(0f))
        val corner = Corner.of(r, s)
        val w = size.width
        val h = size.height
        val path = Path()
        path.moveTo(corner.p, 0f)
        // Clockwise from the top edge: each corner is drawn from its point, the edge it comes in on and the one it
        // leaves.
        listOf(
                Triple(Offset(w, 0f), Offset(1f, 0f), Offset(0f, 1f)),
                Triple(Offset(w, h), Offset(0f, 1f), Offset(-1f, 0f)),
                Triple(Offset(0f, h), Offset(-1f, 0f), Offset(0f, -1f)),
                Triple(Offset(0f, 0f), Offset(0f, -1f), Offset(1f, 0f)),
            )
            .forEach { (point, incoming, outgoing) -> corner.draw(path, point, incoming, outgoing) }
        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is SquircleShape && other.radius == radius && other.smoothing == smoothing

    override fun hashCode(): Int = 31 * radius.hashCode() + smoothing.hashCode()

    override fun toString(): String = "SquircleShape(radius=$radius, smoothing=$smoothing)"
}

/**
 * One smoothed corner of radius [r]: it starts [p] before the corner on the incoming edge, eases in with a cubic over
 * [a] + [b] + [c], follows a circular arc of [arcDegrees], and eases out the same way on the outgoing edge.
 */
private class Corner(
    val p: Float,
    val b: Float,
    val c: Float,
    val d: Float,
    val r: Float,
    val arcDegrees: Float,
) {
    private val a: Float
        get() = 2f * b

    fun draw(path: Path, point: Offset, incoming: Offset, outgoing: Offset) {
        fun at(back: Float, along: Float) = point - incoming * back + outgoing * along
        path.lineTo(at(p, 0f).x, at(p, 0f).y)
        val arcStart = at(p - a - b - c, d)
        path.cubicTo(at(p - a, 0f), at(p - a - b, 0f), arcStart)
        val arcEnd = at(d, p - a - b - c)
        if (arcDegrees > 0f) {
            // The arc as one cubic: its handles lie along the tangents at both ends.
            val k = ARC_CONTROL * tan(Math.toRadians((arcDegrees / QUARTER).toDouble())).toFloat() * r
            // With no smoothing the arc meets the edges themselves, so its tangents are the edges'.
            val startTangent = if (c + d == 0f) incoming else unit(incoming * c + outgoing * d)
            val endTangent = if (c + d == 0f) outgoing else unit(incoming * d + outgoing * c)
            path.cubicTo(arcStart + startTangent * k, arcEnd - endTangent * k, arcEnd)
        }
        path.cubicTo(at(0f, p - a - b), at(0f, p - a), at(0f, p))
    }

    companion object {
        fun of(r: Float, s: Float): Corner {
            val p = (1f + s) * r
            val arcDegrees = QUARTER_DEGREES * (1f - s)
            val arcSection = sin(rad(arcDegrees * HALF)) * r * sqrt(2f)
            val alpha = (QUARTER_DEGREES - arcDegrees) * HALF
            val p3ToP4 = r * tan(rad(alpha * HALF))
            val beta = SMOOTHING_ANGLE * s
            val c = p3ToP4 * cos(rad(beta))
            val d = c * tan(rad(beta))
            val b = (p - arcSection - c - d) / THIRD
            return Corner(p, b, c, d, r, arcDegrees)
        }

        private fun rad(degrees: Float): Float = Math.toRadians(degrees.toDouble()).toFloat()
    }
}

private fun Path.cubicTo(c1: Offset, c2: Offset, end: Offset) = cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)

private fun unit(v: Offset): Offset {
    val length = v.getDistance()
    return if (length == 0f) v else v / length
}
