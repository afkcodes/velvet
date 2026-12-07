package codes.afk.velvet.core.designsystem.component

import android.graphics.ComposeShader
import android.graphics.PorterDuff
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** The edge of a picture a shade grows from; stop positions count from that edge. */
public enum class ShadeEdge {
    Top,
    Bottom,
    Left,
}

/**
 * One stop of a shade: [position] is a share (0 to 1) of the picture's height or width from the edge, [alpha] how dark.
 */
@Immutable public data class ShadeStop(val position: Float, val alpha: Float)

/**
 * One shade over key art: a gradient from [edge] through [stops] (see [artShades]), of the ground it fades the art
 * into, or of its own [color] where it has one (Hanji's top shade on a phone hero is black, `--scrim`, on every paper).
 */
@Immutable
public data class Shade(val edge: ShadeEdge, val stops: List<ShadeStop>, val color: Color = Color.Unspecified)

/** The one shade from [edge] through [stops]: [artShades] with a single [Shade]. */
public fun Modifier.artShade(edge: ShadeEdge, stops: List<ShadeStop>): Modifier = artShades(Shade(edge, stops))

/**
 * The dark shades over key art (over a picture, gradients of the page colour, never glass): each a linear gradient of
 * [ground] (the paper's `bg` the art fades into; Uta's page until every screen passes its own) from its edge through
 * its stops in order of position, drawn over whatever this element holds, so they go on the art's own box or on an
 * empty box laid over the art alike. Text sits only where the shades are darkest, and is drawn after them.
 *
 * However many there are, they are painted as one: one paint whose shader lays each gradient over the ones before it
 * (what drawing them one over another gives), over only the part of the box that some shade darkens. A GPU that fills
 * pixels slowly (a television's) pays for one pass over the shaded part of the screen, not one pass over all of it for
 * each shade: Home's three on a TV are one pass over 87 % of the screen instead of three over the whole. The shader is
 * built once per size.
 *
 * They are all that blends the art into the page and keeps words over the art readable wherever there is no blur (below
 * Android 12): drawn under the picture, they would leave its edge hard and the words on the bare art.
 */
public fun Modifier.artShades(vararg shades: Shade, ground: Color = VelvetColors.page): Modifier =
    this then ArtShadesElement(shades.toList(), ground)

private data class ArtShadesElement(val shades: List<Shade>, val ground: Color) : ModifierNodeElement<ArtShadesNode>() {
    override fun create() = ArtShadesNode(shades, ground)

    override fun update(node: ArtShadesNode) = node.update(shades, ground)

    override fun InspectorInfo.inspectableProperties() {
        name = "artShades"
    }
}

private class ArtShadesNode(private var shades: List<Shade>, private var ground: Color) :
    Modifier.Node(), DrawModifierNode {
    private var builtFor = Size.Unspecified
    private var brush: Brush? = null
    private var areas: List<Rect> = emptyList()

    fun update(shades: List<Shade>, ground: Color) {
        if (shades == this.shades && ground == this.ground) return
        this.shades = shades
        this.ground = ground
        builtFor = Size.Unspecified
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (size.isEmpty() || shades.isEmpty()) return
        if (size != builtFor) {
            brush = ShaderBrush(shadeShader(shades, size, ground))
            areas = shadedAreas(shades, size)
            builtFor = size
        }
        val shade = brush ?: return
        areas.forEach { drawRect(shade, it.topLeft, it.size) }
    }
}

/**
 * [shades] as one shader for a box of [size], each in its own colour or [ground]: each gradient laid over the ones
 * before it, the first lowest.
 */
internal fun shadeShader(shades: List<Shade>, size: Size, ground: Color = VelvetColors.page): Shader =
    shades
        .map { it.gradient(size, ground) }
        .reduce { under, over -> ComposeShader(under, over, PorterDuff.Mode.SRC_OVER) }

private fun Shade.gradient(size: Size, ground: Color): Shader {
    val (from, to) =
        when (edge) {
            ShadeEdge.Top -> Offset.Zero to Offset(0f, size.height)
            ShadeEdge.Bottom -> Offset(0f, size.height) to Offset.Zero
            ShadeEdge.Left -> Offset.Zero to Offset(size.width, 0f)
        }
    val ink = if (color.isSpecified) color else ground
    return LinearGradientShader(
        from = from,
        to = to,
        colors = stops.map { ink.copy(alpha = it.alpha) },
        colorStops = stops.map { it.position },
    )
}

/**
 * How far from its edge, as a share of the box, this shade darkens anything: past the stop after its last dark one it
 * is clear. 1 for a shade that is never clear. Pure.
 */
internal fun Shade.reach(): Float {
    val lastDark = stops.indexOfLast { it.alpha > 0f }
    if (lastDark < 0) return 0f
    return stops.getOrNull(lastDark + 1)?.position ?: 1f
}

/**
 * The parts of a box of [size] that [shades] darken: the box less the rectangle every one of them leaves clear, as at
 * most three rectangles that do not overlap (along the top, along the bottom, and at the left between them). Their
 * edges are on whole pixels, the clear part rounded inwards, so they meet with no seam and cover all that is darkened.
 * Pure.
 */
internal fun shadedAreas(shades: List<Shade>, size: Size): List<Rect> {
    var clearLeft = 0f
    var clearTop = 0f
    var clearBottom = size.height
    shades.forEach { shade ->
        val reach = shade.reach()
        when (shade.edge) {
            ShadeEdge.Left -> clearLeft = max(clearLeft, size.width * reach)
            ShadeEdge.Top -> clearTop = max(clearTop, size.height * reach)
            ShadeEdge.Bottom -> clearBottom = min(clearBottom, size.height * (1f - reach))
        }
    }
    val left = ceil(clearLeft)
    val top = ceil(clearTop)
    val bottom = floor(clearBottom)
    if (left >= size.width || top >= bottom) return listOf(Rect(Offset.Zero, size))
    return listOf(
            Rect(0f, 0f, size.width, top),
            Rect(0f, bottom, size.width, size.height),
            Rect(0f, top, left, bottom),
        )
        .filter { it.width > 0f && it.height > 0f }
}

/** The shades of the Home mockups, and the TV player's. */
public object ArtShades {
    /** Under the status bar on a phone hero: 62 % fading to clear by 15 % of the height. */
    public val PhoneTop: List<ShadeStop> = listOf(ShadeStop(0f, 0.62f), ShadeStop(0.15f, 0f), ShadeStop(1f, 0f))

    /** Behind the phone hero's text: clear by 60 % up, 70 % at 32 %, opaque at the bottom edge. */
    public val PhoneBottom: List<ShadeStop> =
        listOf(ShadeStop(0f, 1f), ShadeStop(0.02f, 1f), ShadeStop(0.32f, 0.7f), ShadeStop(0.6f, 0f), ShadeStop(1f, 0f))

    /** Behind the TV hero's text, on the left: opaque at the edge, 82 % at 30 %, clear by 62 % across. */
    public val TvLeft: List<ShadeStop> =
        listOf(ShadeStop(0f, 1f), ShadeStop(0.3f, 0.82f), ShadeStop(0.62f, 0f), ShadeStop(1f, 0f))

    /** Under the TV's peeking row: opaque at the bottom edge, 60 % at 24 %, clear by 46 %. */
    public val TvBottom: List<ShadeStop> =
        listOf(ShadeStop(0f, 1f), ShadeStop(0.24f, 0.6f), ShadeStop(0.46f, 0f), ShadeStop(1f, 0f))

    /** Where a phone hero's picture goes out of focus behind its text: soft at the bottom, sharp by 55 % up. */
    public val PhoneSoft: SoftFocus =
        SoftFocus(
            ShadeEdge.Bottom,
            listOf(ShadeStop(0f, 1f), ShadeStop(0.3f, 1f), ShadeStop(0.55f, 0f), ShadeStop(1f, 0f)),
        )

    /** Where a TV hero's picture goes out of focus behind its text: soft on the left, sharp by 55 % across. */
    public val TvSoft: SoftFocus =
        SoftFocus(
            ShadeEdge.Left,
            listOf(ShadeStop(0f, 1f), ShadeStop(0.3f, 0.9f), ShadeStop(0.55f, 0f), ShadeStop(1f, 0f)),
        )

    /**
     * Under the TV player's controls, over a film that can be white: Ink at .84 at the foot and .78 through the
     * transport, the seek bar's times and the chapter line (the lowest 150 dp of its 260, enough for secondary words at
     * AA over white), then eased out (a smoothstep) to clear at its top.
     */
    public val TvPlayerBottom: List<ShadeStop> =
        listOf(
            ShadeStop(0f, 0.84f),
            ShadeStop(0.577f, 0.78f),
            ShadeStop(0.662f, 0.7f),
            ShadeStop(0.746f, 0.51f),
            ShadeStop(0.831f, 0.27f),
            ShadeStop(0.915f, 0.08f),
            ShadeStop(1f, 0f),
        )

    /**
     * Under the TV player's title and episode, from the top: .74 through the words (100 dp of its 170), then eased out.
     */
    public val TvPlayerTop: List<ShadeStop> =
        listOf(
            ShadeStop(0f, 0.8f),
            ShadeStop(0.588f, 0.74f),
            ShadeStop(0.671f, 0.66f),
            ShadeStop(0.753f, 0.48f),
            ShadeStop(0.835f, 0.26f),
            ShadeStop(0.918f, 0.08f),
            ShadeStop(1f, 0f),
        )

    /** Under the TV's top bar. */
    public val TvTop: List<ShadeStop> = listOf(ShadeStop(0f, 0.6f), ShadeStop(0.2f, 0f), ShadeStop(1f, 0f))

    /** Under a tile's name (`.tile::after`): 78 % at the bottom edge, 10 % from 70 % up. */
    public val Tile: List<ShadeStop> = listOf(ShadeStop(0f, 0.78f), ShadeStop(0.7f, 0.1f), ShadeStop(1f, 0.1f))
}
