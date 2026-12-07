package codes.afk.velvet.core.designsystem.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A focused card is this much bigger (the mock's `.tv-card.tv-focus`, 1.08). */
internal const val CARD_FOCUS_SCALE = 1.08f

/** It grows about the middle of its width and 40 % of its height (`.tv-card`'s `transform-origin: 50% 40%`). */
internal const val CARD_PIVOT_Y = 0.4f
private val CardPivot = TransformOrigin(0.5f, CARD_PIVOT_Y)

/** The ring around a focused card's art, in the accent: 3 dp (`box-shadow: 0 0 0 3px var(--accent)`). */
private val CardRing = 3.dp

/** The art's hairline at rest (`inset 0 0 0 1px var(--line)`). */
private val Rim = 1.dp

/** The art's shadow on the light paper is black at 14 %. */
private const val PAPER_SHADOW_ALPHA = 0.14f

/**
 * How far beyond a TV card's bounds the light of a focused card reaches: a row leaves this much unclipped room around
 * its cards, and a screen keeps it on the screen.
 */
public val CardLightReach: Dp = 48.dp

/** The light is the picture at 90 % on a dark paper and at 70 % on the light one (`.vv-halo`). */
private const val HALO_OPACITY_DARK = 0.9f
private const val HALO_OPACITY_LIGHT = 0.7f

private const val HALO_DELAY_MILLIS = 50L
private const val HALO_IN_MILLIS = 700
private const val HALO_OUT_MILLIS = 160

/** CSS `ease`, which the light fades in and out on. */
private val CssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/**
 * TV focus on a card, the one treatment (ADR 0020, the owner's words: "the highlight should be same as the accent
 * colour selected only the tint comes from poster colors"): the card grows to [CARD_FOCUS_SCALE], its art takes a
 * [CardRing] in the accent, and its own picture, blurred and saturated, glows behind it (the Projector light,
 * [ProjectorHalo]). Nothing else on the screen dims.
 *
 * State lives in [Animatable]s that only [follow] writes and only draw, layout and graphics-layer lambdas read, so a
 * focus move recomposes nothing.
 */
@Stable
internal class CardFocus(
    private val slot: CardSlot,
    private val corner: Dp,
    private val colors: State<VelvetColorScheme>,
    artwork: State<Painter>,
    haloArt: State<HaloArt?>,
    kind: CardKind,
) {
    /** 0 at rest, 1 focused; the spring overshoots a little past 1. */
    private val grow = Animatable(0f)
    private val glow = Animatable(0f)
    private val light = ProjectorHalo(artwork, haloArt, kind)

    /** On the card's outermost element: a focused card is drawn above its neighbours, so none covers its light. */
    val lift: Modifier = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0, zIndex = if (slot.focused.value) 1f else 0f) }
    }

    /** On everything the card shows (its art and the words under it), which grow together. */
    val card: Modifier = Modifier.graphicsLayer {
        val grown = 1f + (CARD_FOCUS_SCALE - 1f) * grow.value
        scaleX = grown
        scaleY = grown
        transformOrigin = CardPivot
        clip = false
    }

    /**
     * On the art's box, outside its clip: the light behind it, the art's shadow on the light paper (on a dark one it
     * would not be seen, so it is not drawn), and the ring around it.
     */
    val art: Modifier = Modifier.drawWithCache {
        val ring = CardRing.toPx()
        val stroke = Stroke(ring)
        val radius = CornerRadius(corner.toPx() + ring / 2f)
        val ringOrigin = Offset(-ring / 2f, -ring / 2f)
        val ringSize = Size(size.width + ring, size.height + ring)
        onDrawBehind {
            val scheme = colors.value
            val halo = glow.value
            if (halo > 0f) {
                with(light) { drawHalo(halo * if (scheme.isDark) HALO_OPACITY_DARK else HALO_OPACITY_LIGHT) }
            }
            if (!scheme.isDark) with(paperShadow) { drawShadow(PAPER_SHADOW_ALPHA, corner) }
            val shown = grow.value.coerceIn(0f, 1f)
            if (shown > 0f) drawRoundRect(scheme.accent, ringOrigin, ringSize, radius, stroke, alpha = shown)
        }
    }

    /**
     * On the art, inside its clip and over the picture: its hairline at rest (`.vv-art::after`), which gives way to the
     * ring as the card takes focus.
     */
    val rim: Modifier = Modifier.drawWithCache {
        val line = Rim.toPx()
        val stroke = Stroke(line)
        val radius = CornerRadius(corner.toPx() - line / 2f)
        val origin = Offset(line / 2f, line / 2f)
        val inner = Size(size.width - line, size.height - line)
        onDrawWithContent {
            drawContent()
            val rest = 1f - grow.value.coerceIn(0f, 1f)
            if (rest > 0f) drawRoundRect(colors.value.line, origin, inner, radius, stroke, alpha = rest)
        }
    }

    /** The art's shadow on the light paper (`0 6px 14px rgba(0,0,0,.14)`): one paint for the card, made once. */
    private val paperShadow = SoftShadow(offsetX = 0.dp, offsetY = 6.dp, blur = 14.dp, spread = 0.dp)

    /**
     * Follows focus until cancelled: drives every animation, and has the light's picture loaded when it is first lit.
     */
    suspend fun follow() = coroutineScope {
        launch { snapshotFlow { slot.focused.value }.collect { onFocusChanged(it) } }
        launch { light.follow { slot.focused.value } }
    }

    private suspend fun onFocusChanged(focused: Boolean) = coroutineScope {
        launch { grow.animateTo(if (focused) 1f else 0f, VelvetMotion.focusSpring) }
        launch {
            if (focused) {
                delay(HALO_DELAY_MILLIS)
                glow.animateTo(1f, tween(HALO_IN_MILLIS, easing = CssEase))
            } else {
                glow.animateTo(0f, tween(HALO_OUT_MILLIS, easing = CssEase))
            }
        }
    }
}

/**
 * The focus of one card at [slot], remembered: its light reads [artwork] (or [halo], for art in graphics memory) and
 * its ring the theme's accent, both inside draw lambdas, so a new picture or a new accent redraws and never recomposes.
 */
@Composable
internal fun rememberCardFocus(
    kind: CardKind,
    corner: Dp,
    artwork: Painter,
    halo: HaloArt?,
    slot: CardSlot,
): CardFocus {
    val colors = rememberUpdatedState(VelvetTheme.colors)
    val currentArtwork = rememberUpdatedState(artwork)
    val currentHalo = rememberUpdatedState(halo)
    val focus = remember(kind, corner, slot) { CardFocus(slot, corner, colors, currentArtwork, currentHalo, kind) }
    LaunchedEffect(focus) { focus.follow() }
    return focus
}
