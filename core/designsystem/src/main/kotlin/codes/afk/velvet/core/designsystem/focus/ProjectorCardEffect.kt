package codes.afk.velvet.core.designsystem.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.layout
import codes.afk.velvet.core.designsystem.perf.PerfSwitch
import codes.afk.velvet.core.designsystem.perf.PerfSwitches
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A focused card is this much bigger, times its kind's gain (1 for posters, 0.5 for wide cards). */
internal const val PROJECTOR_GROWTH = 0.12f

/** Text under a dimmed card keeps this much of its opacity. */
private const val LABEL_DIMMED_ALPHA = 0.82f

private const val HALO_DELAY_MILLIS = 50
private const val HALO_IN_MILLIS = 700
private const val HALO_OUT_MILLIS = 160
private const val GLINT_DELAY_MILLIS = 140L
private const val GLINT_MILLIS = 850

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
    private val slot: CardSlot,
    spotlight: Spotlight,
    artwork: State<Painter>,
    haloArt: State<HaloArt?>,
) : CardFocusEffect {
    /** 0 at rest, 1 focused; the spring overshoots a little past 1. */
    private val scale = Animatable(0f)
    private val dimmer = Dimmer(spotlight, slot.focused)
    private val halo = Animatable(0f)
    private val glint = Animatable(0f)
    private val light = ProjectorHalo(artwork, haloArt, kind)
    private var wasFocused = false

    /** Where the card grows from: chosen when it gains focus, and kept while it shrinks back. */
    private var pivot by mutableStateOf(CardPivot.Center)

    override val lift: Modifier = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0, zIndex = if (slot.focused.value) 1f else 0f) }
    }

    // PerfSwitches: the profile build's TV Home bisect (tools/tv-home-bisect.md); all on in other builds.
    override val frame: Modifier =
        Modifier.graphicsLayer {
                val growth = if (PerfSwitches.isOn(PerfSwitch.FocusScale)) scale.value else 0f
                val grown = 1f + PROJECTOR_GROWTH * kind.focusGain * growth
                scaleX = grown
                scaleY = grown
                transformOrigin = pivot
                clip = false
            }
            .drawBehind {
                if (halo.value > 0f && PerfSwitches.isOn(PerfSwitch.Halo)) with(light) { drawHalo(halo.value) }
            }

    override val surface: Modifier =
        Modifier.graphicsLayer {
                shape = if (PerfSwitches.isOn(PerfSwitch.CardClip)) VelvetShapes.art else RectangleShape
                clip = true
                colorFilter = if (PerfSwitches.isOn(PerfSwitch.CardDim)) ProjectorDim.filter(dimmer.level) else null
            }
            .drawWithCache {
                val brush = glintBrush(size.width)
                onDrawWithContent {
                    drawContent()
                    if (PerfSwitches.isOn(PerfSwitch.Glint)) drawGlint(brush, glint.value)
                }
            }

    override val logo: Modifier = Modifier

    // A label is lines of words that do not overlap: each drawn at the alpha is the label dimmed, with no buffer (a
    // buffer would be kept for every dimmed card's label while a card is lit).
    override val label: Modifier = Modifier.graphicsLayer {
        alpha = 1f - (1f - LABEL_DIMMED_ALPHA) * dimmer.level
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }

    /**
     * Follows focus until cancelled: drives every animation, and has the light's picture loaded when it is first lit.
     */
    suspend fun follow() = coroutineScope {
        launch { snapshotFlow { slot.focused.value }.collect { onFocusChanged(it) } }
        launch { dimmer.follow() }
        launch { light.follow { slot.focused.value } }
    }

    private suspend fun onFocusChanged(isFocused: Boolean) {
        if (isFocused == wasFocused) return
        wasFocused = isFocused
        if (isFocused) pivot = slot.pivotOnFocus()
        coroutineScope {
            launch { scale.animateTo(if (isFocused) 1f else 0f, VelvetMotion.focusSpring) }
            launch { animateHalo(isFocused) }
            if (isFocused) launch { sweepGlint() }
        }
    }

    private suspend fun animateHalo(isFocused: Boolean) {
        if (isFocused) {
            delay(HALO_DELAY_MILLIS.toLong())
            halo.animateTo(1f, tween(HALO_IN_MILLIS, easing = CssEase))
        } else {
            halo.animateTo(0f, tween(HALO_OUT_MILLIS, easing = CssEase))
        }
    }

    private suspend fun sweepGlint() {
        glint.snapTo(0f)
        delay(GLINT_DELAY_MILLIS)
        glint.animateTo(1f, tween(GLINT_MILLIS, easing = GlintEasing))
    }
}
