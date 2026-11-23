package codes.afk.velvet.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp

/**
 * Velvet's own glyph, not Remix's: the active Search. Remix's search fills are a solid blob and its `search-2-line`
 * barely differs from the line at rest, so the active Search is the very geometry of `search-line` (a ring of radius 8
 * about (11, 11) and a handle out to the corner, on Remix's 24 grid) drawn [WEIGHT] times as thick. Drawn as strokes,
 * so the ring and the handle thicken about their own centre lines, as a heavier weight of the same icon would.
 */
internal val VelvetSearchBold: ImageVector by
    lazy(LazyThreadSafetyMode.PUBLICATION) {
        val ink = SolidColor(Color.Black)
        val ring =
            PathBuilder()
                .moveTo(CENTRE - RING, CENTRE)
                .arcToRelative(RING, RING, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = RING * 2, dy1 = 0f)
                .arcToRelative(RING, RING, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = -RING * 2, dy1 = 0f)
                .close()
                .nodes
        // From the ring's centre line, along the diagonal, to where search-line's handle ends square across it.
        val handle = PathBuilder().moveTo(HANDLE_FROM, HANDLE_FROM).lineTo(HANDLE_TO, HANDLE_TO).nodes
        ImageVector.Builder("velvet-search-bold", GRID.dp, GRID.dp, GRID, GRID)
            .addPath(ring, stroke = ink, strokeLineWidth = STROKE)
            .addPath(handle, stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Butt)
            .build()
    }

/** How much thicker than `search-line` the active Search is drawn. */
internal const val WEIGHT = 1.35f

/** `search-line`'s ring is 2 thick (radii 7 and 9), and so is its handle. */
private const val LINE = 2f
private const val STROKE = LINE * WEIGHT
private const val GRID = 24f
private const val CENTRE = 11f
private const val RING = 8f

/** The ring's centre line on the diagonal: 11 + 8 / sqrt(2). */
private const val HANDLE_FROM = 16.657f

/** The middle of the square end of search-line's handle, (20.8995, 22.3137) to (22.3137, 20.8995). */
private const val HANDLE_TO = 21.6066f
