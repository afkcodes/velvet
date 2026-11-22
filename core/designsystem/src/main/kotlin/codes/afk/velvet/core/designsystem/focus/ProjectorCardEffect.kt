package codes.afk.velvet.core.designsystem.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.layout
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** A focused card is this much bigger, times its kind's gain (1 for posters, 0.5 for wide cards). */
private const val FOCUS_GROWTH = 0.12f

/** Text under a dimmed card keeps this much of its opacity. */
private const val LABEL_DIMMED_ALPHA = 0.82f

private const val HALO_DELAY_MILLIS = 50
private const val HALO_IN_MILLIS = 700
private const val HALO_OUT_MILLIS = 160
private const val GLINT_DELAY_MILLIS = 140L
private const val GLINT_MILLIS = 850

private val EaseCss = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private val GlintEasing = CubicBezierEasing(0.3f, 0.6f, 0.2f, 1f)

/**
 * Projector for one card: the house lights go down on every other card, the focused one springs up, spills its own
 * colours onto the black and catches one glint as it arrives.
 *
 * State lives in [Animatable]s that only [follow] writes and only draw, layout and graphics-layer lambdas read, so a
 * focus move recomposes nothing.
 */
@Stable
internal class ProjectorCardEffect(
    private val kind: CardKind,
    private val pivot: TransformOrigin,
    private val spotlight: Spotlight,
    private val focused: State<Boolean>,
    artwork: State<Painter>,
) : CardFocusEffect {
    /** 0 at rest, 1 focused; the spring overshoots a little past 1. */
    private val scale = Animatable(0f)
    private val dim = Animatable(0f)
    private val halo = Animatable(0f)
    private val glint = Animatable(0f)
    private val light = ProjectorHalo(artwork, kind)
    private var inSpotlight = false

    override val lift: Modifier = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0, zIndex = if (focused.value) 1f else 0f) }
    }

    override val frame: Modifier =
        Modifier.graphicsLayer {
                val grown = 1f + FOCUS_GROWTH * kind.focusGain * scale.value
                scaleX = grown
                scaleY = grown
                transformOrigin = pivot
                clip = false
            }
            .drawBehind { if (halo.value > 0f) with(light) { drawHalo(halo.value) } }

    override val surface: Modifier =
        Modifier.graphicsLayer {
                shape = VelvetShapes.card
                clip = true
                colorFilter = dimFilter(dim.value)
            }
            .drawWithCache {
                val brush = glintBrush(size.width)
                onDrawWithContent {
                    drawContent()
                    drawGlint(brush, glint.value)
                }
            }

    override val label: Modifier = Modifier.graphicsLayer { alpha = 1f - (1f - LABEL_DIMMED_ALPHA) * dim.value }

    /** Follows focus until cancelled: keeps the spotlight informed and drives every animation. */
    suspend fun follow() = coroutineScope {
        launch { snapshotFlow { focused.value }.collectLatest { onFocusChanged(it) } }
        launch {
            snapshotFlow { spotlight.isLit && !focused.value }
                .collectLatest { dimmed ->
                    dim.animateTo(if (dimmed) 1f else 0f, tween(VelvetMotion.DimMillis, easing = EaseCss))
                }
        }
    }

    /** Tells the spotlight this card is gone, so a card removed while focused cannot leave the others dimmed. */
    fun release() {
        if (inSpotlight) spotlight.leave()
        inSpotlight = false
    }

    private suspend fun onFocusChanged(isFocused: Boolean) {
        if (isFocused == inSpotlight) return
        inSpotlight = isFocused
        if (isFocused) spotlight.enter() else spotlight.leave()
        coroutineScope {
            launch { scale.animateTo(if (isFocused) 1f else 0f, VelvetMotion.focusSpring) }
            launch { animateHalo(isFocused) }
            if (isFocused) launch { sweepGlint() }
        }
    }

    private suspend fun animateHalo(isFocused: Boolean) {
        if (isFocused) {
            delay(HALO_DELAY_MILLIS.toLong())
            halo.animateTo(1f, tween(HALO_IN_MILLIS, easing = EaseCss))
        } else {
            halo.animateTo(0f, tween(HALO_OUT_MILLIS, easing = EaseCss))
        }
    }

    private suspend fun sweepGlint() {
        glint.snapTo(0f)
        delay(GLINT_DELAY_MILLIS)
        glint.animateTo(1f, tween(GLINT_MILLIS, easing = GlintEasing))
    }
}
