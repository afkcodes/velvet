package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.SoftShadow
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/** The art's shadow on the light paper (`--vv-art-shadow` there: `0 6px 14px rgba(0,0,0,.14)`). */
private const val PAPER_SHADOW_ALPHA = 0.14f
private val Rim = 1.dp

/**
 * Hanji's art (`.vv-art`) on a box, in [colors]: radius 12, the ground's second surface under a picture still on its
 * way, a hairline over what the box holds, and on the light paper a soft shadow under it. On a dark paper that shadow
 * would not be seen, so none is drawn: a row of cards on Ink costs no shadows. What the box holds is clipped to its
 * corners and drawn between the ground and the hairline. Nothing is allocated while it draws.
 */
public fun Modifier.art(colors: VelvetColorScheme): Modifier =
    this then ArtShadowElement(colors.isDark) then Modifier.clip(VelvetShapes.sm) then
        ArtGroundElement(colors.surface2, colors.line)

private data class ArtShadowElement(val dark: Boolean) : ModifierNodeElement<ArtShadowNode>() {
    override fun create() = ArtShadowNode(dark)

    override fun update(node: ArtShadowNode) {
        node.dark = dark
    }
}

private class ArtShadowNode(var dark: Boolean) : Modifier.Node(), DrawModifierNode {
    private val shadow = SoftShadow(offsetX = 0.dp, offsetY = 6.dp, blur = 14.dp, spread = 0.dp)

    override fun ContentDrawScope.draw() {
        if (!dark) with(shadow) { drawShadow(PAPER_SHADOW_ALPHA, VelvetRadius.sm) }
        drawContent()
    }
}

private data class ArtGroundElement(val ground: Color, val line: Color) : ModifierNodeElement<ArtGroundNode>() {
    override fun create() = ArtGroundNode(ground, line)

    override fun update(node: ArtGroundNode) {
        node.ground = ground
        node.line = line
    }
}

private class ArtGroundNode(var ground: Color, var line: Color) : Modifier.Node(), DrawModifierNode {
    private var stroke: Stroke? = null

    override fun ContentDrawScope.draw() {
        drawRect(ground)
        drawContent()
        val width = Rim.toPx()
        val rim = stroke?.takeIf { it.width == width } ?: Stroke(width).also { stroke = it }
        drawRoundRect(
            line,
            topLeft = Offset(width / 2f, width / 2f),
            size = Size(size.width - width, size.height - width),
            cornerRadius = CornerRadius(VelvetRadius.sm.toPx() - width / 2f),
            style = rim,
        )
    }
}
