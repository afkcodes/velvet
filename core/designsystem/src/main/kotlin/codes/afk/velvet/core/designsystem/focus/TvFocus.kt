package codes.afk.velvet.core.designsystem.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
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

    /**
     * Words' ink: [rest] at rest, turning to [focused] (exactly, once focus has come) as focus comes; read while
     * drawing, so a focus move recomposes nothing. Make it once (`remember`), not on every composition.
     */
    public fun ink(rest: Color, focused: Color): ColorProducer = ColorProducer { focusLerp(rest, focused, value) }
}

/**
 * What a TV control looks like at rest and in focus, the one treatment (ADR 0020, amended 2026-12-07: no ring): it
 * grows to [scale] and its fill goes from [rest] (and its [restLine] hairline, over a picture) to [focused]: the exact
 * accent for a control of words, the lighter surface for rich content, nothing for a picture. Behind it, a glow of the
 * title's colour where it has one ([tint]) at [glow] strength, else Hanji's paper shadow on the light paper and nothing
 * on the dark ones; a [glow] of 0 draws neither (for what has no fill of its own). [corner] is its corner radius, or
 * null for a pill or a circle. Two looks are the same when their values are and their [tint] is the same holder
 * ([TitleTint] is known by identity: its colour may come later).
 */
@Stable
internal data class FocusLook(
    val rest: Color,
    val restLine: Color,
    val focused: Color,
    val tint: TitleTint?,
    val corner: Dp? = null,
    val scale: Float = TV_FOCUS_SCALE,
    val glow: Float = TINT_GLOW_ALPHA,
)

/**
 * From [rest] at 0 to [focused] at 1 (a focus's progress, which may overshoot): each end exactly, so what has focus
 * shows the exact accent and not a colour rounded through [lerp]'s Oklab; between the ends, [lerp]'s mix.
 */
internal fun focusLerp(rest: Color, focused: Color, fraction: Float): Color =
    when {
        fraction <= 0f -> rest
        fraction >= 1f -> focused
        else -> lerp(rest, focused, fraction)
    }

/**
 * TV focus for a control whose focus [interactions] reports (a tv-material `Surface`'s source): [look]'s fill, growth
 * and glow, drawn behind its content and outside its bounds, animated by [progress]. Put it outside the surface's own
 * modifiers so its clip does not cut the glow.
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
        val corner = look.corner?.toPx() ?: (size.minDimension / 2f)
        if (shown > 0f) drawGlow(corner, shown)
        val fill = focusLerp(look.rest, look.focused, shown)
        if (fill.alpha > 0f) drawRoundRect(fill, cornerRadius = CornerRadius(corner))
        if (shown < 1f) drawHairline(look.restLine, corner, 1f - shown)
        drawContent()
    }

    /**
     * On the title's colour, a glow of it; with none, a soft shadow on the light paper and nothing on the dark ones.
     */
    private fun ContentDrawScope.drawGlow(corner: Float, shown: Float) {
        if (look.glow <= 0f) return
        val tint = look.tint?.color?.takeIf { it.isSpecified }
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
            style = hairline(),
            alpha = alpha,
        )
    }

    /** The hairline's stroke, made once for the screen's density: nothing is allocated while focus animates. */
    private fun ContentDrawScope.hairline(): Stroke {
        val width = Hairline.toPx()
        return made?.takeIf { it.width == width } ?: Stroke(width).also { made = it }
    }

    private var made: Stroke? = null
}

/**
 * Moves [progress] with this element's focus, on the spring every TV control grows on: for a focusable whose own
 * drawing shows its focus (the player's seek bar), which reads [progress] while drawing, so moving focus recomposes
 * nothing. Put it before the element's `focusable()`.
 */
public fun Modifier.followFocus(progress: TvFocusProgress): Modifier = this then FollowFocusElement(progress)

private data class FollowFocusElement(val progress: TvFocusProgress) : ModifierNodeElement<FollowFocusNode>() {
    override fun create() = FollowFocusNode(progress)

    override fun update(node: FollowFocusNode) {
        node.progress = progress
    }
}

private class FollowFocusNode(var progress: TvFocusProgress) : Modifier.Node(), FocusEventModifierNode {
    private var focused = false

    override fun onFocusEvent(focusState: FocusState) {
        if (focusState.isFocused == focused || !isAttached) return
        focused = focusState.isFocused
        val animatable = progress.animatable
        val target = if (focused) 1f else 0f
        coroutineScope.launch { animatable.animateTo(target, spring(FOCUS_DAMPING, FOCUS_STIFFNESS)) }
    }
}
