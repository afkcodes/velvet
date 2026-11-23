package codes.afk.velvet.core.designsystem.frost

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.max

/** A capsule: any radius past half the shorter side. */
public val GlassPill: Dp = 999.dp

/**
 * This surface as frost (Uta's "nav" glass): what [backdrop] holds behind it, redrawn through a blur of 26 dp and a
 * saturation of 1.5, clipped to a rounded rectangle of [radius], under a warm tint, a soft sheen from the top, a
 * hairline rim and a brighter top edge. Then the content.
 *
 * The backdrop is drawn small (about a twentieth on the POCO) into a layer of its own with the blur on it, a little
 * wider than the surface so what is about to pass under its edge is already in the light, and stretched back up.
 * Nothing recomposes while the content behind moves: the render thread redraws the blur from the recorded node. Over a
 * shared backdrop (`rememberBackdrop(shared = true)`) the glass instead draws its part of the one blur of the whole
 * backdrop that every piece of glass over it shares.
 *
 * [tracks] is read while drawing, so the glass redraws as it changes: pass it for glass that moves across its backdrop
 * (a pager's page swiping over the art behind it). Below Android 12, with blurs turned off, or with no backdrop, the
 * glass is [Frost.Solid] with the same tint, sheen and rim.
 */
public fun Modifier.frostGlass(
    backdrop: Backdrop?,
    radius: Dp = GlassPill,
    tracks: (() -> Unit)? = null,
    style: GlassStyle = GlassStyle.Nav,
): Modifier = this then FrostGlassElement(backdrop, radius, tracks, style)

/**
 * Which of Uta's glass recipes a surface is. [Nav]: the chrome's and the buttons' (blur 26, tint `#1C1A18` .32).
 * [Sheet]: a sheet's, the mock's `.sheet` (blur 30, saturate 1.5, tint `#161619` .74, a sheen of white .06 to .015 at
 * 30 %, a white .05 rim and a .10 top edge): darker, so the rows on it read over any page.
 */
public enum class GlassStyle {
    Nav,
    Sheet,
}

private data class FrostGlassElement(
    private val backdrop: Backdrop?,
    private val radius: Dp,
    private val tracks: (() -> Unit)?,
    private val style: GlassStyle,
) : ModifierNodeElement<FrostGlassNode>() {
    override fun create() = FrostGlassNode(backdrop, radius, tracks, style)

    override fun update(node: FrostGlassNode) = node.update(backdrop, radius, tracks, style)

    override fun InspectorInfo.inspectableProperties() {
        name = "frostGlass"
        properties["radius"] = radius
    }
}

private class FrostGlassNode(
    private var backdrop: Backdrop?,
    private var radius: Dp,
    private var tracks: (() -> Unit)?,
    private var style: GlassStyle,
) : Modifier.Node(), DrawModifierNode {
    private var blur: GraphicsLayer? = null
    private var effectFor = -1f

    // Rebuilt when the size or the corner changes, and not otherwise.
    private var builtFor = Size.Unspecified
    private val clip = Path()
    private var corner = CornerRadius.Zero
    private var sheen: Brush? = null
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimOuter = RectF()
    private val rimInner = RectF()

    private val recipe: GlassRecipe
        get() = if (style == GlassStyle.Sheet) Frost.SheetGlass else Frost.NavGlass

    fun update(backdrop: Backdrop?, radius: Dp, tracks: (() -> Unit)?, style: GlassStyle) {
        if (radius != this.radius || style != this.style) builtFor = Size.Unspecified
        if (style != this.style) effectFor = -1f
        this.backdrop = backdrop
        this.radius = radius
        this.tracks = tracks
        this.style = style
        invalidateDraw()
    }

    override fun onDetach() {
        blur?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        blur = null
        effectFor = -1f
    }

    override fun ContentDrawScope.draw() {
        tracks?.invoke()
        prepare()
        val source = backdrop
        val coordinates = source?.blurrable()
        if (source != null && coordinates != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val origin = coordinates.localPositionOf(requireLayoutCoordinates(), Offset.Zero)
            drawBackdrop(source, origin, coordinates.size)
        } else {
            drawRoundRect(color = Frost.Solid, cornerRadius = corner)
        }
        drawRoundRect(color = recipe.tint, cornerRadius = corner)
        sheen?.let { drawRoundRect(brush = it, cornerRadius = corner) }
        drawRim()
        drawContent()
    }

    private fun DrawScope.prepare() {
        if (builtFor == size) return
        builtFor = size
        corner = CornerRadius(radius.toPx().coerceAtMost(size.minDimension / 2f))
        clip.rewind()
        clip.addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner))
        sheen = Brush.verticalGradient(*recipe.sheen.toTypedArray())
        rimPaint.color = recipe.rimTop.toArgb()
        rimOuter.set(0f, 0f, size.width, size.height)
        rimInner.set(0f, Frost.RimTopWidth.toPx(), size.width, size.height)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun ContentDrawScope.drawBackdrop(source: Backdrop, origin: Offset, bounds: IntSize) {
        val shared = source.shared ?: return drawOwnBlur(source, origin, bounds)
        val k = glassBlurScale(density)
        val one = shared.of(style)
        val inner =
            IntSize(ceil(bounds.width * k).toInt().coerceAtLeast(1), ceil(bounds.height * k).toInt().coerceAtLeast(1))
        one.update(this, source.layer, inner, k, recipe.blur.toPx() * k, recipe.saturation)
        drawRoundRect(color = Frost.Ground, cornerRadius = corner)
        // The one blur of the whole backdrop, laid back where the backdrop stands, seen through this glass's shape.
        clipPath(clip) {
            translate(-origin.x, -origin.y) { scale(1f / k, 1f / k, pivot = Offset.Zero) { drawLayer(one.held) } }
        }
    }

    /** What lies behind this glass alone, drawn small into a layer of its own with the blur on it. */
    @RequiresApi(Build.VERSION_CODES.S)
    private fun ContentDrawScope.drawOwnBlur(source: Backdrop, origin: Offset, bounds: IntSize) {
        val k = glassBlurScale(density)
        val layer = blur ?: requireGraphicsContext().createGraphicsLayer().also { blur = it }
        val sigma = recipe.blur.toPx() * k
        if (effectFor != sigma) {
            layer.renderEffect = glassEffect(sigma, recipe.saturation)
            effectFor = sigma
        }
        // A little past its own edges, but never past what the backdrop holds: outside it is nothing, and a blur
        // fading into nothing would darken the glass's ends. At the edge the blur's clamp keeps the last colour.
        val margin = Frost.BlurMargin.toPx()
        val left = margin.coerceAtMost(origin.x).coerceAtLeast(0f)
        val top = margin.coerceAtMost(origin.y).coerceAtLeast(0f)
        val right = margin.coerceAtMost(bounds.width - origin.x - size.width).coerceAtLeast(0f)
        val bottom = margin.coerceAtMost(bounds.height - origin.y - size.height).coerceAtLeast(0f)
        val inner =
            IntSize(
                ceil((size.width + left + right) * k).toInt().coerceAtLeast(1),
                ceil((size.height + top + bottom) * k).toInt().coerceAtLeast(1),
            )
        layer.record(this, layoutDirection, inner) {
            scale(k, k, pivot = Offset.Zero) { translate(left - origin.x, top - origin.y) { drawLayer(source.layer) } }
        }
        drawRoundRect(color = Frost.Ground, cornerRadius = corner)
        clipPath(clip) { translate(-left, -top) { scale(1f / k, 1f / k, pivot = Offset.Zero) { drawLayer(layer) } } }
    }

    private fun DrawScope.drawRim() {
        // `inset 0 0 0 1px`: a line just inside the edge.
        val width = Frost.RimAllWidth.toPx()
        drawRoundRect(
            color = recipe.rimAll,
            topLeft = Offset(width / 2f, width / 2f),
            size = Size(size.width - width, size.height - width),
            cornerRadius = CornerRadius((corner.x - width / 2f).coerceAtLeast(0f)),
            style = Stroke(width),
        )
        // `inset 0 1px 0`: the top edge catching light, the shape less itself moved down 1 dp. A double round rect is
        // drawn analytically, where a path would need a mask; it arrived in Android 10.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val innerRadius = corner.x.coerceAtMost(rimInner.height() / 2f)
            drawIntoCanvas {
                it.nativeCanvas.drawDoubleRoundRect(
                    rimOuter,
                    corner.x,
                    corner.x,
                    rimInner,
                    innerRadius,
                    innerRadius,
                    rimPaint,
                )
            }
        }
    }
}

/**
 * The radius Android asks for to get a Gaussian of [sigma] pixels. CSS writes a blur by its standard deviation,
 * `RenderEffect` by a radius, and between them is the platform's `sigma = radius * .57735 + .5`. Pure.
 */
public fun blurRadiusFor(sigma: Float): Float = max(0f, (sigma - SIGMA_BIAS) / SIGMA_PER_RADIUS)

private const val SIGMA_BIAS = .5f
private const val SIGMA_PER_RADIUS = .57735f

/** A blur of [sigma] and then a saturation of [saturation], as CSS's `blur() saturate()`. */
@RequiresApi(Build.VERSION_CODES.S)
internal fun glassEffect(sigma: Float, saturation: Float): androidx.compose.ui.graphics.RenderEffect {
    val radius = blurRadiusFor(sigma)
    val blurred = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
    val saturate = ColorMatrix().apply { setSaturation(saturation) }
    return RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(saturate), blurred).asComposeRenderEffect()
}
