package codes.afk.velvet.feature.setup.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.setup.WALL_COLUMNS
import kotlinx.collections.immutable.ImmutableList

// `.wall`: 30 dp past each side, from 20 dp above the top, 420 dp tall; five columns 10 dp apart of 2:3 posters, the
// second and fourth raised 40 dp, the three rows stretched over the 420 dp as CSS grid does.
private val WallOutset = 30.dp
private val WallTop = (-20).dp
private val WallHeight = 420.dp
private const val WALL_ROWS = 3
private val WallGap = 10.dp
private val Raised = 40.dp
private const val POSTER_ASPECT = 1.5f

// The wall is at half strength, fading out from solid at the top, .6 at 45 %, to nothing: the same as the paper laid
// over it at 1 - .5 x that, so .5 at the top, .7 at 45 % and whole at the foot.
private const val FADE_AT = .45f
private const val VEIL_TOP = .5f
private const val VEIL_MID = .7f

/** The poster's own picture is decoded about this wide: a fifth of a phone's width. */
private val DecodeWidth = 84.dp

/**
 * The wall of [posters] behind Setup (`.wall`): the posters Velvet already holds, five a row, fading into the page. It
 * is drawn flat, in one pass over the posters: each is painted whole, then the paper is laid over the wall, thin at its
 * top and whole at its foot, so no layer or buffer is made. It takes no touch and says nothing to a screen reader. With
 * no posters (the very first run) it draws nothing.
 */
@Composable
internal fun PosterWall(posters: ImmutableList<String>, modifier: Modifier = Modifier) {
    if (posters.isEmpty()) return
    val colors = VelvetTheme.colors
    Layout(
        content = {
            posters.forEach { url ->
                Image(
                    rememberArtwork(url, DecodeWidth, DecodeWidth * POSTER_ASPECT, arrives = true),
                    contentDescription = null,
                    modifier = Modifier.clip(VelvetShapes.sm).background(colors.surface2),
                    contentScale = ContentScale.Crop,
                )
            }
        },
        modifier = modifier.offset(y = WallTop).clearAndSetSemantics {}.paperVeil(colors.bg),
    ) { measurables, constraints ->
        val outset = WallOutset.roundToPx()
        val gap = WallGap.roundToPx()
        val width = (constraints.maxWidth + outset * 2 - gap * (WALL_COLUMNS - 1)) / WALL_COLUMNS
        val height = (width * POSTER_ASPECT).toInt()
        val fixed = Constraints.fixed(width, height)
        // CSS grid rows stretch to fill the 420 dp: each row's track is (height - gaps) / rows, the poster at its top.
        val wallHeight = WallHeight.roundToPx()
        val pitch = (wallHeight - gap * (WALL_ROWS - 1)) / WALL_ROWS + gap
        val placeables = measurables.map { it.measure(fixed) }
        layout(constraints.maxWidth, wallHeight) {
            placeables.forEachIndexed { index, poster ->
                val column = index % WALL_COLUMNS
                val row = index / WALL_COLUMNS
                val raise = if (column % 2 == 1) Raised.roundToPx() else 0
                poster.place(
                    x = -outset + column * (width + gap),
                    y = row * pitch - raise,
                )
            }
        }
    }
}

/** The paper laid over the wall after it is drawn: one rectangle of one gradient, made once for its size. */
private fun Modifier.paperVeil(paper: Color): Modifier = drawWithCache {
    val veil =
        Brush.verticalGradient(
            0f to paper.copy(alpha = VEIL_TOP),
            FADE_AT to paper.copy(alpha = VEIL_MID),
            1f to paper,
            endY = size.height,
        )
    onDrawWithContent {
        drawContent()
        drawRect(veil)
    }
}
