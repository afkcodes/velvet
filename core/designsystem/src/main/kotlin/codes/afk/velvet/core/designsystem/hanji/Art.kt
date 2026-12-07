package codes.afk.velvet.core.designsystem.hanji

import android.graphics.Path as AndroidPath
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.SoftShadow
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius

/** The art's shadow on the light paper (`--vv-art-shadow` there: `0 6px 14px rgba(0,0,0,.14)`). */
private const val PAPER_SHADOW_ALPHA = 0.14f
/** The art's hairline (`.vv-art::after`): this wide, in the scheme's `line`. */
public val ArtHairline: Dp = 1.dp

/**
 * Hanji's art (`.vv-art`) on a box, in [colors]: radius 12, the ground's second surface under a picture still on its
 * way, a hairline over what the box holds, and on the light paper a soft shadow under it. On a dark paper that shadow
 * would not be seen, so none is drawn: a row of cards on Ink costs no shadows. What the box holds is clipped to its
 * corners and drawn between the ground and the hairline. Nothing is allocated while it draws.
 */
public fun Modifier.art(colors: VelvetColorScheme): Modifier = artFrame(colors).artGround(colors).artRim(colors)

/**
 * The part of [art] that stays where the art stands: its shadow and its corners. A picture that flies (a phone tile
 * opening its title) takes its ground with it ([artGround] on the picture) and the hairline with what stands on it
 * ([artRim]), so nothing of it is left on the page while it is away.
 */
public fun Modifier.artFrame(colors: VelvetColorScheme): Modifier =
    this then ArtShadowElement(colors.isDark) then ArtCornersElement

/**
 * The art's corners: what the box holds is clipped to a rounded rectangle as a path, as a flyer's picture is
 * (`FlyerPainter`), so a tile and its picture in flight round their corners pixel for pixel and the swap as it lands
 * changes nothing. A path that is a rounded rectangle is clipped by the GPU as cheaply as a layer's outline.
 */
private object ArtCornersElement : ModifierNodeElement<ArtCornersNode>() {
    override fun create() = ArtCornersNode()

    override fun update(node: ArtCornersNode) = Unit

    override fun hashCode(): Int = javaClass.hashCode()

    override fun equals(other: Any?): Boolean = other === this
}

private class ArtCornersNode : Modifier.Node(), DrawModifierNode {
    private val corners = Path()

    override fun ContentDrawScope.draw() {
        val radius = VelvetRadius.sm.toPx()
        corners.rewind()
        corners.asAndroidPath().addRoundRect(0f, 0f, size.width, size.height, radius, radius, AndroidPath.Direction.CW)
        clipPath(corners) { this@draw.drawContent() }
    }
}

/**
 * Hanji's art on a TV card, drawn with no clip: a TV card's [picture] comes cut to the art's corners, with its hairline
 * in it, where it is decoded (`rememberCardArtwork`), and whatever stands on it keeps inside those corners, because a
 * clip per card, every frame, is the costliest thing a television's GPU does on a screen of cards. While [picture] has
 * nothing to show (it has no size yet) the card draws the ground at the art's corners and the hairline over what the
 * box holds itself; once it has come, the card paints its pixels once, in one draw. On the light paper the shadow is
 * under it, as [art].
 */
public fun Modifier.cardArt(colors: VelvetColorScheme, picture: Painter): Modifier =
    this then ArtShadowElement(colors.isDark) then CardGroundElement(colors.surface2, colors.line, picture)

private data class CardGroundElement(val ground: Color, val line: Color, val picture: Painter) :
    ModifierNodeElement<CardGroundNode>() {
    override fun create() = CardGroundNode(ground, line, picture)

    override fun update(node: CardGroundNode) {
        node.ground = ground
        node.line = line
        node.picture = picture
    }
}

private class CardGroundNode(var ground: Color, var line: Color, var picture: Painter) :
    Modifier.Node(), DrawModifierNode {
    private var stroke: Stroke? = null

    override fun ContentDrawScope.draw() {
        // Read while drawing: the picture arriving redraws the card, and composes nothing.
        val missing = !picture.intrinsicSize.isSpecified
        if (missing) drawRoundRect(ground, cornerRadius = CornerRadius(VelvetRadius.sm.toPx()))
        drawContent()
        if (missing) drawHairline(line, stroke?.takeIf { it.width == ArtHairline.toPx() } ?: newStroke())
    }

    private fun ContentDrawScope.newStroke(): Stroke = Stroke(ArtHairline.toPx()).also { stroke = it }
}

/** The art's ground under what the box holds: the second surface, where a picture is still on its way. */
public fun Modifier.artGround(colors: VelvetColorScheme): Modifier = this then ArtGroundElement(colors.surface2)

/** The art's hairline over what the box holds (`.vv-art::after`). */
public fun Modifier.artRim(colors: VelvetColorScheme): Modifier = this then ArtRimElement(colors.line)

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

private data class ArtGroundElement(val ground: Color) : ModifierNodeElement<ArtGroundNode>() {
    override fun create() = ArtGroundNode(ground)

    override fun update(node: ArtGroundNode) {
        node.ground = ground
    }
}

private class ArtGroundNode(var ground: Color) : Modifier.Node(), DrawModifierNode {
    override fun ContentDrawScope.draw() {
        drawRect(ground)
        drawContent()
    }
}

private data class ArtRimElement(val line: Color) : ModifierNodeElement<ArtRimNode>() {
    override fun create() = ArtRimNode(line)

    override fun update(node: ArtRimNode) {
        node.line = line
    }
}

private class ArtRimNode(var line: Color) : Modifier.Node(), DrawModifierNode {
    private var stroke: Stroke? = null

    override fun ContentDrawScope.draw() {
        drawContent()
        val width = ArtHairline.toPx()
        drawHairline(line, stroke?.takeIf { it.width == width } ?: Stroke(width).also { stroke = it })
    }
}

/** The art's hairline, [rim] wide, just inside the box's corners. */
private fun DrawScope.drawHairline(line: Color, rim: Stroke) {
    val width = rim.width
    drawRoundRect(
        line,
        topLeft = Offset(width / 2f, width / 2f),
        size = Size(size.width - width, size.height - width),
        cornerRadius = CornerRadius(VelvetRadius.sm.toPx() - width / 2f),
        style = rim,
    )
}
