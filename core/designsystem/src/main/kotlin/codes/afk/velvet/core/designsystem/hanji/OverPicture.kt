package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.SoftShadow
import codes.afk.velvet.core.designsystem.theme.LocalVelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlin.math.max

/**
 * Over a picture or the film a control carries its own dark (ADR 0020, `--vv-over`): the scheme's scrim at 60 % in a
 * pill, or in a rounded rectangle of [radius], with its hairline (`--vv-over-line`) where [hairline] says (buttons and
 * cards; the times and the chapter's chip have none). Drawn behind the content in one pass, with nothing allocated and
 * no layer; the colours are the current scheme's (use it in a `StageTheme`: the player is a stage).
 */
public fun Modifier.overFill(radius: Dp? = null, hairline: Boolean = false): Modifier =
    this then OverFillElement(radius, hairline)

private data class OverFillElement(val radius: Dp?, val hairline: Boolean) : ModifierNodeElement<OverFillNode>() {
    override fun create() = OverFillNode(radius, hairline)

    override fun update(node: OverFillNode) {
        node.radius = radius
        node.hairline = hairline
        node.invalidateDraw()
    }
}

private class OverFillNode(var radius: Dp?, var hairline: Boolean) :
    Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var stroke: Stroke? = null

    // The scheme is read where it is drawn, so a change of paper redraws it.
    override fun ContentDrawScope.draw() {
        val scheme = currentValueOf(LocalVelvetColors)
        val corner = CornerRadius(radius?.toPx() ?: (size.height / 2f))
        drawRoundRect(scheme.over, cornerRadius = corner)
        if (hairline) {
            val width = HAIRLINE.toPx()
            val line = stroke?.takeIf { it.width == width } ?: Stroke(width).also { stroke = it }
            val half = width / 2f
            drawRoundRect(
                scheme.overLine,
                topLeft = Offset(half, half),
                size = Size(size.width - width, size.height - width),
                cornerRadius = CornerRadius(max(corner.x - half, 0f)),
                style = line,
            )
        }
        drawContent()
    }
}

/**
 * Words free on a picture or the film (the player's title and the line under it, `.vv-ls`): no outline and no box, only
 * a soft shadow under the letters (`0 1px 2px` black at 55 % and `0 2px 20px` at 65 %) that keeps them seen over a
 * bright frame. The wide shadow is drawn by an invisible copy of the words under them, which is never read out.
 */
@Composable
public fun PictureText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = VelvetTheme.colors.onScrim,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    PictureText(AnnotatedString(text), style, modifier, color, maxLines, overflow)
}

/** [PictureText] of words with styles of their own in places ([text]'s spans). */
@Composable
public fun PictureText(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = VelvetTheme.colors.onScrim,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val density = LocalDensity.current
    val shadows = remember(style, color, density) { PictureShadows(style, color, density) }
    Box(modifier) {
        BasicText(
            text,
            Modifier.clearAndSetSemantics {},
            style = shadows.wide,
            maxLines = maxLines,
            overflow = overflow,
        )
        BasicText(text, style = shadows.near, maxLines = maxLines, overflow = overflow)
    }
}

/** The two shadows of [PictureText] in [style]: the near one on the words in [color], the wide one on their copy. */
private class PictureShadows(style: TextStyle, color: Color, density: Density) {
    val near: TextStyle =
        style.copy(
            color = color,
            shadow = with(density) { Shadow(Ink.copy(alpha = NEAR_ALPHA), Offset(0f, 1.dp.toPx()), radius(2.dp)) },
        )

    val wide: TextStyle =
        style.copy(
            color = Color.Transparent,
            shadow = with(density) { Shadow(Ink.copy(alpha = WIDE_ALPHA), Offset(0f, 2.dp.toPx()), radius(20.dp)) },
        )

    /** The platform's shadow radius that blurs as CSS's blur of [css] does (Skia's sigma is `.57735 r + .5`). */
    private fun Density.radius(css: Dp): Float = max(0f, (css.toPx() / 2f - SIGMA_OFFSET) / SIGMA_PER_RADIUS)

    private companion object {
        val Ink = Color.Black
        const val NEAR_ALPHA = .55f
        const val WIDE_ALPHA = .65f
        const val SIGMA_PER_RADIUS = .57735f
        const val SIGMA_OFFSET = .5f
    }
}

/** The ink button over the film (the phone's Pause, `.pp-mid .ink`): `0 8px 24px` black at 35 % and a faint edge. */
private val InkDrop = SoftShadow(offsetX = 0.dp, offsetY = 8.dp, blur = 24.dp, spread = 0.dp)
private const val INK_DROP_ALPHA = .35f
private const val INK_EDGE_ALPHA = .1f

/**
 * The ink button over the film stands out of it: a soft shadow under its circle and a faint dark edge round it (the
 * phone's Pause). Drawn behind what follows, a circle as large as the box.
 */
public fun Modifier.inkLift(): Modifier = drawBehind {
    with(InkDrop) { drawShadow(INK_DROP_ALPHA, (size.minDimension / 2f).toDp()) }
    drawCircle(Color.Black.copy(alpha = INK_EDGE_ALPHA), radius = size.minDimension / 2f + 1.dp.toPx())
}
