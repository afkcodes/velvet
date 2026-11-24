package codes.afk.velvet.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.model.SubtitleEdge
import kotlin.math.max

// What keeps the subtitles' words readable over any picture: the edges of [Subtitles].

// The shadow, as the style page's mock writes it: `0 1px 3px rgba(0,0,0,.9), 0 0 8px rgba(0,0,0,.6)`.
private val HardShadowDrop = 1.dp
private val HardShadowBlur = 3.dp
private const val HARD_SHADOW_ALPHA = .9f
private val SoftShadowBlur = 8.dp
private const val SOFT_SHADOW_ALPHA = .6f

// The outline's stroke and the box's room around the words, as shares of the letters' size, so they grow with them.
private const val OUTLINE_EM = .12f
private const val BOX_SIDE_EM = .4f
private const val BOX_TOP_EM = .12f
private const val BOX_CORNER_EM = .2f

/** Skia turns a shadow's radius into a standard deviation as `0.57735 * radius + 0.5`; CSS's blur is twice it. */
private const val SIGMA_PER_RADIUS = .57735f
private const val SIGMA_OFFSET = .5f

/** What each edge draws with, worked out once for a size: the two shadows, the outline's stroke, the box's room. */
internal class Edges(val soft: TextStyle, val hard: TextStyle, val outline: TextStyle, val boxSide: Dp, val boxTop: Dp)

@Composable
internal fun rememberEdges(type: TextStyle, scale: Float): Edges {
    val density = LocalDensity.current
    return remember(type, scale, density) { edgesOf(type, scale, density) }
}

private fun edgesOf(type: TextStyle, scale: Float, density: Density): Edges =
    with(density) {
        val letters = type.fontSize.toPx()
        Edges(
            soft =
                type.copy(
                    color = Color.Transparent,
                    shadow =
                        Shadow(edge(SOFT_SHADOW_ALPHA), Offset.Zero, shadowRadius((SoftShadowBlur * scale).toPx())),
                ),
            hard =
                type.copy(
                    shadow =
                        Shadow(
                            edge(HARD_SHADOW_ALPHA),
                            Offset(0f, (HardShadowDrop * scale).toPx()),
                            shadowRadius((HardShadowBlur * scale).toPx()),
                        )
                ),
            outline =
                type.copy(
                    color = VelvetColors.subtitleEdge,
                    drawStyle = Stroke(width = letters * OUTLINE_EM, join = StrokeJoin.Round),
                ),
            boxSide = (letters * BOX_SIDE_EM).toDp(),
            boxTop = (letters * BOX_TOP_EM).toDp(),
        )
    }

private fun edge(alpha: Float): Color = VelvetColors.subtitleEdge.copy(alpha = alpha)

/** The platform's shadow radius that blurs as CSS's [cssBlurPx] does. */
private fun shadowRadius(cssBlurPx: Float): Float = max(0f, (cssBlurPx / 2f - SIGMA_OFFSET) / SIGMA_PER_RADIUS)

/**
 * [text] in [type] with its [edge]: a box of [box] behind it, a dark line around its letters, or the two shadows (the
 * soft one drawn by an invisible copy of the words under them). The copies under the words are never read out.
 */
@Composable
internal fun EdgedText(text: AnnotatedString, type: TextStyle, edge: SubtitleEdge, box: Color, edges: Edges) {
    when (edge) {
        SubtitleEdge.Box -> {
            val corner = RoundedCornerShape(edges.boxSide * BOX_CORNER_EM / BOX_SIDE_EM)
            BasicText(
                text,
                Modifier.background(box, corner).padding(horizontal = edges.boxSide, vertical = edges.boxTop),
                style = type,
            )
        }
        SubtitleEdge.None -> BasicText(text, style = type)
        SubtitleEdge.Shadow ->
            Box {
                BasicText(text.inkless(), Modifier.clearAndSetSemantics {}, style = edges.soft)
                BasicText(text, style = edges.hard)
            }
        SubtitleEdge.Outline ->
            Box {
                BasicText(text.inkless(), Modifier.clearAndSetSemantics {}, style = edges.outline)
                BasicText(text, style = type)
            }
    }
}

/** [this] without the colours its file gave it, so an edge drawn from it is all in the edge's own colour. */
private fun AnnotatedString.inkless(): AnnotatedString =
    if (spanStyles.none { it.item.color != Color.Unspecified }) this
    else
        AnnotatedString(
            text,
            spanStyles =
                spanStyles.map { AnnotatedString.Range(it.item.copy(color = Color.Unspecified), it.start, it.end) },
        )
