package codes.afk.velvet.core.designsystem.frost

import android.graphics.BlendMode
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil

/**
 * The status bar over a page that has moved: what passes under the clock is blurred (14 dp, saturation 1.3) under a
 * veil of ink at 62 % that fades out a little below the bar, with no hard edge. [shown] (0 to 1, read while drawing)
 * fades it in once the page has scrolled; at 0 it draws and blurs nothing. Put it last in the screen's box, over the
 * content [backdrop] records.
 */
@Composable
public fun StatusBarStrip(backdrop: Backdrop, modifier: Modifier = Modifier, shown: () -> Float = { 1f }) {
    val bar = WindowInsets.statusBars.getTop(LocalDensity.current)
    val height = with(LocalDensity.current) { bar.toDp() } + Frost.TopStripBelowBar
    Spacer(
        modifier
            .fillMaxWidth()
            .height(height)
            .clearAndSetSemantics {}
            .then(SoftStripElement(StripKind.Top, backdrop, shown))
    )
}

/**
 * The bottom of a page under the floating navigation: what passes under the tab bar is blurred a little (8 dp) and
 * darkened, solid from the bottom to about half way up and clear at the top. 120 dp tall; align it to the bottom.
 */
@Composable
public fun ChromeFade(backdrop: Backdrop, modifier: Modifier = Modifier) {
    Spacer(
        modifier
            .fillMaxWidth()
            .height(Frost.FadeHeight)
            .clearAndSetSemantics {}
            .then(SoftStripElement(StripKind.Bottom, backdrop, null))
    )
}

private data class SoftStripElement(
    private val kind: StripKind,
    private val backdrop: Backdrop,
    private val shown: (() -> Float)?,
) : ModifierNodeElement<SoftStripNode>() {
    override fun create() = SoftStripNode(kind, backdrop, shown)

    override fun update(node: SoftStripNode) = node.update(kind, backdrop, shown)

    override fun InspectorInfo.inspectableProperties() {
        name = "softBlurStrip"
        properties["kind"] = kind
    }
}

private class SoftStripNode(
    private var kind: StripKind,
    private var backdrop: Backdrop,
    private var shown: (() -> Float)?,
) : Modifier.Node(), DrawModifierNode {
    private var blur: GraphicsLayer? = null
    private var effectFor = Size.Unspecified
    private var ink: Brush? = null
    private var inkFor = -1f

    fun update(kind: StripKind, backdrop: Backdrop, shown: (() -> Float)?) {
        if (kind != this.kind) {
            effectFor = Size.Unspecified
            inkFor = -1f
        }
        this.kind = kind
        this.backdrop = backdrop
        this.shown = shown
        invalidateDraw()
    }

    override fun onDetach() {
        blur?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        blur = null
        effectFor = Size.Unspecified
    }

    override fun ContentDrawScope.draw() {
        val share = (shown?.invoke() ?: 1f).coerceIn(0f, 1f)
        if (share <= 0f) return
        val coordinates = backdrop.blurrable()
        if (coordinates != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            drawBlurred(backdrop, coordinates.localPositionOf(requireLayoutCoordinates(), Offset.Zero), share)
        }
        if (inkFor != share) {
            ink = inkBrush(kind, share)
            inkFor = share
        }
        ink?.let { drawRect(it) }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun ContentDrawScope.drawBlurred(source: Backdrop, origin: Offset, share: Float) {
        val k = Frost.STRIP_INPUT_SCALE
        val inner =
            IntSize(ceil(size.width * k).toInt().coerceAtLeast(1), ceil(size.height * k).toInt().coerceAtLeast(1))
        val layer = blur ?: requireGraphicsContext().createGraphicsLayer().also { blur = it }
        if (effectFor != size) {
            val sigma = (if (kind == StripKind.Top) Frost.TopStripBlur else Frost.FadeBlur).toPx() * k
            layer.renderEffect = stripEffect(kind, sigma, inner.height.toFloat())
            effectFor = size
        }
        layer.alpha = share
        layer.record(this, layoutDirection, inner) {
            scale(k, k, pivot = Offset.Zero) { translate(-origin.x, -origin.y) { drawLayer(source.layer) } }
        }
        scale(1f / k, 1f / k, pivot = Offset.Zero) { drawLayer(layer) }
    }
}

/** Blur (and for the top strip, saturate), then the strip's mask as an alpha over the result: one effect. */
@RequiresApi(Build.VERSION_CODES.S)
private fun stripEffect(kind: StripKind, sigma: Float, height: Float): androidx.compose.ui.graphics.RenderEffect {
    val radius = blurRadiusFor(sigma)
    val blurred = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
    val toned =
        if (kind == StripKind.Top) {
            val saturate = ColorMatrix().apply { setSaturation(Frost.TOP_STRIP_SATURATION) }
            RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(saturate), blurred)
        } else {
            blurred
        }
    val solid = Color.Black.toArgb()
    val clear = Color.Transparent.toArgb()
    val mask =
        when (kind) {
            StripKind.Top ->
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    height,
                    intArrayOf(solid, solid, clear),
                    floatArrayOf(0f, Frost.TOP_STRIP_SOLID_TO, 1f),
                    Shader.TileMode.CLAMP,
                )
            StripKind.Bottom ->
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    height,
                    intArrayOf(clear, solid, solid),
                    floatArrayOf(0f, 1f - Frost.FADE_SOLID_TO, 1f),
                    Shader.TileMode.CLAMP,
                )
        }
    return RenderEffect.createBlendModeEffect(toned, RenderEffect.createShaderEffect(mask), BlendMode.DST_IN)
        .asComposeRenderEffect()
}
