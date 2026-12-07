package codes.afk.velvet.core.designsystem.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.LocalVelvetColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A focused button, pill or segment grows to this (`.tv-focus.hj-btn`, 1.06). */
public const val TV_FOCUS_SCALE: Float = 1.06f

/** The ring a focused control takes in the accent: 2 dp outside its edge (`box-shadow: 0 0 0 2px var(--accent)`). */
private val Ring = 2.dp
private val Hairline = 1.dp

/** Hanji's snappy spring (damping 28, stiffness 380, mass 1): a ratio of .72, a small overshoot. */
private const val FOCUS_DAMPING = 0.72f
private const val FOCUS_STIFFNESS = 380f

/**
 * Tinted, a soft glow of the title's colour (`0 8px 26px` at 60 %). With no tint, a shadow, only where it shows: on the
 * light paper, Hanji's paper shadow (`0 6px 14px` at .14, `vv.css`), lighter than the mock's `0 12px 32px` at .55,
 * which greys the warm white; on Ink and Charcoal a black shadow is lost in the ground, so it is not drawn at all.
 */
private val TintGlow = SoftShadow(offsetX = 0.dp, offsetY = 8.dp, blur = 26.dp, spread = 0.dp)
internal const val TINT_GLOW_ALPHA = 0.6f
private val PlainShadow = SoftShadow(offsetX = 0.dp, offsetY = 6.dp, blur = 14.dp, spread = 0.dp)
private const val PLAIN_SHADOW_ALPHA = 0.14f

/**
 * How far a TV control is into its focus, 0 at rest to 1 (a little past it as it springs). The control's own node
 * drives it; what is inside (its words, its glyph) reads it while drawing, so nothing recomposes as focus moves.
 */
@Stable
public class TvFocusProgress {
    internal val animatable = Animatable(0f)

    /** Read in draw, layout or graphics-layer lambdas only. */
    public val value: Float
        get() = animatable.value
}

/**
 * What a TV control looks like at rest and in focus, the one treatment (ADR 0020): it grows to [scale] and takes a ring
 * in [ring] (the accent). Its fill goes from [rest] (and its [restLine] hairline, over a picture) to the title's colour
 * where it may take one ([tint]), and otherwise to [plain]: the lighter surface where there is no picture. A row takes
 * the title's colour mixed into its surface instead ([tintMix]: the colour's share, over [ground]) under a softer glow
 * ([glow], the glow's strength). [corner] is its corner radius, or null for a pill or a circle.
 */
@Stable
internal class FocusLook(
    val rest: Color,
    val restLine: Color,
    val plain: Color,
    val ring: Color,
    val tint: TitleTint?,
    val corner: Dp? = null,
    val scale: Float = TV_FOCUS_SCALE,
    val tintMix: Float = 1f,
    val ground: Color = Color.Transparent,
    val glow: Float = TINT_GLOW_ALPHA,
) {
    /** The fill in focus on the title's [color]: the colour itself, or for a row mixed into its [ground]. */
    fun tinted(color: Color): Color = if (tintMix >= 1f) color else lerp(ground, color, tintMix)

    override fun equals(other: Any?): Boolean =
        other is FocusLook &&
            rest == other.rest &&
            restLine == other.restLine &&
            plain == other.plain &&
            ring == other.ring &&
            tint === other.tint &&
            corner == other.corner &&
            scale == other.scale &&
            tintMix == other.tintMix &&
            ground == other.ground &&
            glow == other.glow

    override fun hashCode(): Int {
        var result = rest.hashCode()
        result = 31 * result + restLine.hashCode()
        result = 31 * result + plain.hashCode()
        result = 31 * result + ring.hashCode()
        result = 31 * result + (tint?.hashCode() ?: 0)
        result = 31 * result + (corner?.hashCode() ?: 0)
        result = 31 * result + scale.hashCode()
        result = 31 * result + tintMix.hashCode()
        result = 31 * result + ground.hashCode()
        return 31 * result + glow.hashCode()
    }
}

/**
 * TV focus for a control whose focus [interactions] reports (a tv-material `Surface`'s source): [look]'s fill, growth,
 * ring and glow, drawn behind its content and outside its bounds, animated by [progress]. Put it outside the surface's
 * own modifiers so its clip does not cut the ring or the glow.
 */
internal fun Modifier.tvFocus(interactions: InteractionSource, progress: TvFocusProgress, look: FocusLook): Modifier =
    this then TvFocusElement(interactions, progress, look)

private data class TvFocusElement(
    val interactions: InteractionSource,
    val progress: TvFocusProgress,
    val look: FocusLook,
) : ModifierNodeElement<TvFocusNode>() {
    override fun create() = TvFocusNode(interactions, progress, look)

    override fun update(node: TvFocusNode) {
        node.update(interactions, progress, look)
    }
}

private class TvFocusNode(
    private var interactions: InteractionSource,
    private var progress: TvFocusProgress,
    private var look: FocusLook,
) : Modifier.Node(), LayoutModifierNode, DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var focuses = 0
    private var following: Job? = null

    override fun onAttach() {
        follow()
    }

    fun update(interactions: InteractionSource, progress: TvFocusProgress, look: FocusLook) {
        val newSource = interactions != this.interactions || progress !== this.progress
        this.interactions = interactions
        this.progress = progress
        this.look = look
        if (newSource && isAttached) follow()
        invalidateDraw()
    }

    /** Follows the focus [interactions] reports, in place of whatever it followed before. */
    private fun follow() {
        following?.cancel()
        focuses = 0
        val source = interactions
        val animatable = progress.animatable
        following = coroutineScope.launch {
            source.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> focuses++
                    is FocusInteraction.Unfocus -> focuses--
                    else -> return@collect
                }
                val target = if (focuses > 0) 1f else 0f
                launch { animatable.animateTo(target, spring(FOCUS_DAMPING, FOCUS_STIFFNESS)) }
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val grown = 1f + (look.scale - 1f) * progress.value
                scaleX = grown
                scaleY = grown
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val shown = progress.value.coerceIn(0f, 1f)
        val tint = look.tint?.color?.takeIf { it.isSpecified }
        val corner = look.corner?.toPx() ?: (size.minDimension / 2f)
        if (shown > 0f) drawGlow(tint, corner, shown)
        val fill = lerp(look.rest, if (tint != null) look.tinted(tint) else look.plain, shown)
        if (fill.alpha > 0f) drawRoundRect(fill, cornerRadius = CornerRadius(corner))
        if (shown < 1f) drawHairline(look.restLine, corner, 1f - shown)
        if (shown > 0f) drawRing(look.ring, corner, shown)
        drawContent()
    }

    /**
     * On the title's colour, a glow of it; with none, a soft shadow on the light paper and nothing on the dark ones.
     */
    private fun ContentDrawScope.drawGlow(tint: Color?, corner: Float, shown: Float) {
        val cornerDp = corner.toDp()
        if (tint != null) with(TintGlow) { drawShadow(shown * look.glow, cornerDp, color = tint) }
        else if (!currentValueOf(LocalVelvetColors).isDark) {
            with(PlainShadow) { drawShadow(shown * PLAIN_SHADOW_ALPHA, cornerDp) }
        }
    }

    private fun ContentDrawScope.drawHairline(color: Color, corner: Float, alpha: Float) {
        if (color.alpha <= 0f) return
        val half = Hairline.toPx() / 2f
        drawRoundRect(
            color,
            topLeft = Offset(half, half),
            size = Size(size.width - 2 * half, size.height - 2 * half),
            cornerRadius = CornerRadius((corner - half).coerceAtLeast(0f)),
            style = strokes().hairline,
            alpha = alpha,
        )
    }

    private fun ContentDrawScope.drawRing(color: Color, corner: Float, alpha: Float) {
        val half = Ring.toPx() / 2f
        drawRoundRect(
            color,
            topLeft = Offset(-half, -half),
            size = Size(size.width + 2 * half, size.height + 2 * half),
            cornerRadius = CornerRadius(corner + half),
            style = strokes().ring,
            alpha = alpha,
        )
    }

    /** The two strokes, made once for the screen's density: nothing is allocated while focus animates. */
    private fun ContentDrawScope.strokes(): Strokes =
        made?.takeIf { it.density == density }
            ?: Strokes(density, Stroke(Ring.toPx()), Stroke(Hairline.toPx())).also {
                made = it
            }

    private var made: Strokes? = null

    private class Strokes(val density: Float, val ring: Stroke, val hairline: Stroke)
}
