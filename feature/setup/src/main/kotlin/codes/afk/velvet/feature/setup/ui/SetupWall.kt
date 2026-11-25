package codes.afk.velvet.feature.setup.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.setup.WALL_COLUMNS
import kotlinx.collections.immutable.ImmutableList

// `.wall`: 30 dp past each side, from 20 dp above the top, 420 dp tall; five columns 10 dp apart of 2:3 posters, the
// second and fourth raised 40 dp, the three rows stretched over the 420 dp as CSS grid does; at half strength, fading
// out from solid at the top, .6 at 45 %, to nothing.
private val WallOutset = 30.dp
private val WallTop = (-20).dp
private val WallHeight = 420.dp
private const val WALL_ROWS = 3
private val WallGap = 10.dp
private val Raised = 40.dp
private const val WALL_ALPHA = .5f
private const val FADE_AT = .45f
private const val FADE_MID = .6f
private const val POSTER_ASPECT = 1.5f

/** The poster's own picture is decoded about this wide: a fifth of a phone's width. */
private val DecodeWidth = 84.dp

/**
 * The wall of [posters] behind Setup (`.wall`): the posters Velvet already holds, five a row, fading into the page. It
 * takes no touch and says nothing to a screen reader. With no posters (the very first run) it draws nothing.
 */
@Composable
internal fun PosterWall(posters: ImmutableList<String>, modifier: Modifier = Modifier) {
    if (posters.isEmpty()) return
    Layout(
        content = {
            posters.forEach { url ->
                Image(
                    rememberArtwork(url, DecodeWidth, DecodeWidth * POSTER_ASPECT, arrives = true),
                    contentDescription = null,
                    modifier = Modifier.clip(VelvetShapes.art).background(VelvetColors.card),
                    contentScale = ContentScale.Crop,
                )
            }
        },
        modifier = modifier.offset(y = WallTop).clearAndSetSemantics {}.wallFade(),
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

/** Half strength, and the mask that fades it into the page, drawn in one offscreen pass. */
private fun Modifier.wallFade(): Modifier = graphicsLayer {
    alpha = WALL_ALPHA
    compositingStrategy = CompositingStrategy.Offscreen
}
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(
                0f to Color.Black,
                FADE_AT to Color.Black.copy(alpha = FADE_MID),
                1f to Color.Transparent,
                endY = size.height,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
