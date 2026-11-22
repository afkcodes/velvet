package codes.afk.velvet.core.designsystem.focus

import android.graphics.Matrix
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import codes.afk.velvet.core.designsystem.theme.TitleTint
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** The swing's keyframes, from the prototype's `tiltIn`: it starts, reaches its furthest at 55%, and settles. */
private const val SWING_MILLIS = 800
private const val SWING_PEAK_AT = 0.55f
private const val START_SCALE = 1.01f
private const val PEAK_GROWTH = 0.115f
private const val SETTLED_GROWTH = 0.1f
private const val START_YAW = 22f
private const val PEAK_YAW = -4f
private const val START_PITCH = -16f
private const val PEAK_PITCH = 3f

/** CSS `perspective(1200px)` at 1080p. */
private const val PERSPECTIVE_DP = 600f

private val SwingEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

private const val SHEEN_MILLIS = 900
private const val SHEEN_START_ANGLE = 110f
private const val SHEEN_LEAN_PER_TRAVEL = 40f
private const val SHEEN_PEAK_ALPHA = 0.28f
private const val SHEEN_END_AT = 0.42f
private const val SHEEN_RESTING_ALPHA = 0.25f

private const val LOGO_MILLIS = 700
private const val LOGO_SIDEWAYS_DP = 6f
private const val LOGO_LIFT_DP = -4f
private const val LOGO_GROWTH = 0.08f
private const val LOGO_SHADOW_ALPHA = 0.5f
private const val RELEASE_MILLIS = 500
private const val SHADOW_TINT_SHARE = 0.5f

/** Other cards, while one is focused, keep 70% of their brightness. */
private val DepthDim = DimLevels(brightness = 0.7f)

/** `0 46px 80px -30px`, thrown sideways by 30 px against the travel. */
private val DepthShadow = SoftShadow(offsetX = 15.dp, offsetY = 23.dp, blur = 40.dp, spread = (-15).dp)

/** `drop-shadow(0 10px 18px)` under the floating logo. */
private val LogoShadow = SoftShadow(offsetX = 0.dp, offsetY = 5.dp, blur = 9.dp, spread = 0.dp)
private val CardRadius = 12.dp

/**
 * Depth for one card: when it gains focus it swings in from the direction of the last D-pad move, its logo floats
 * forward, a sheen crosses it and its shadow falls away from the travel. Every value is an [Animatable] that only
 * [follow] writes and layer and draw lambdas read, so a move recomposes nothing and allocates nothing per frame.
 */
@Stable
internal class DepthCardEffect(
    private val kind: CardKind,
    private val slot: CardSlot,
    private val travel: Travel,
    private val tint: State<TitleTint>,
    spotlight: Spotlight,
) : CardFocusEffect {
    /** 0 as the swing starts, 1 when it is over. */
    private val swing = Animatable(1f)

    /** 1 while the card has focus, and fading to 0 after it loses it: everything below is scaled by it. */
    private val presence = Animatable(0f)
    private val sheen = Animatable(SHEEN_RESTING_ALPHA)
    private val logoFloat = Animatable(0f)
    private val dimmer = Dimmer(spotlight, slot.focused)
    private var wasFocused = false

    /**
     * The direction the card arrived from, taken when it gained focus. [dx] is state because the sheen is cached on it.
     */
    private var dx by mutableIntStateOf(0)
    private var dy = 0
    private var pivot by mutableStateOf(CardPivot.Center)

    private fun swingValue(start: Float, peak: Float, end: Float): Float {
        val progress = swing.value
        return if (progress < SWING_PEAK_AT) {
            lerp(start, peak, SwingEasing.transform(progress / SWING_PEAK_AT))
        } else {
            lerp(peak, end, SwingEasing.transform((progress - SWING_PEAK_AT) / (1f - SWING_PEAK_AT)))
        }
    }

    override val lift: Modifier = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.place(0, 0, zIndex = if (slot.focused.value) 1f else 0f)
        }
    }

    private val perspective = Perspective()

    // A layer of its own, so a frame of the swing redraws this card and nothing around it.
    override val frame: Modifier =
        Modifier.graphicsLayer { clip = false }
            .drawWithContent {
                val here = presence.value
                if (here <= 0f) return@drawWithContent drawContent()
                val canvas = drawContext.canvas
                canvas.save()
                canvas.nativeCanvas.concat(tilt(here))
                with(DepthShadow) {
                    drawShadow(tint.value.tint, SHADOW_TINT_SHARE, here, CardRadius, travel = -dx.toFloat())
                }
                drawContent()
                canvas.restore()
            }

    /** The card's pose at this moment, [here] being how present it is: scale, turn and perspective about its pivot. */
    private fun DrawScope.tilt(here: Float): Matrix {
        val grown = swingValue(START_SCALE, 1f + PEAK_GROWTH * kind.focusGain, 1f + SETTLED_GROWTH * kind.focusGain)
        return perspective.matrixFor(
            scale = 1f + (grown - 1f) * here,
            yaw = swingValue(dx * START_YAW, dx * PEAK_YAW, 0f) * here,
            pitch = swingValue(dy * START_PITCH, dy * PEAK_PITCH, 0f) * here,
            distance = PERSPECTIVE_DP * density,
            pivotX = pivot.pivotFractionX * size.width,
            pivotY = pivot.pivotFractionY * size.height,
        )
    }

    override val surface: Modifier =
        Modifier.graphicsLayer {
                shape = VelvetShapes.card
                clip = true
                colorFilter = DepthDim.filter(dimmer.level)
            }
            .drawWithCache {
                val brush = sheenBrush(size.width, size.height, dx)
                onDrawWithContent {
                    drawContent()
                    drawRect(brush, alpha = sheen.value * presence.value)
                }
            }

    override val label: Modifier = Modifier

    override val logo: Modifier =
        Modifier.graphicsLayer {
                val floating = logoFloat.value
                translationX = dx * LOGO_SIDEWAYS_DP * density * floating
                translationY = LOGO_LIFT_DP * density * floating
                scaleX = 1f + LOGO_GROWTH * floating
                scaleY = scaleX
                clip = false
            }
            .drawBehind {
                val floating = logoFloat.value
                if (floating > 0f) {
                    with(LogoShadow) { drawShadow(Color.Black, 0f, LOGO_SHADOW_ALPHA * floating, 0.dp) }
                }
            }

    /** Follows focus until cancelled. */
    suspend fun follow() = coroutineScope {
        launch { snapshotFlow { slot.focused.value }.collectLatest { onFocusChanged(it) } }
        launch { dimmer.follow() }
    }

    private suspend fun onFocusChanged(isFocused: Boolean) {
        if (isFocused == wasFocused) return
        wasFocused = isFocused
        if (isFocused) arrive() else leave()
    }

    private suspend fun arrive() {
        dx = travel.dx
        dy = travel.dy
        travel.take()
        pivot = slot.pivotOnFocus()
        presence.snapTo(1f)
        swing.snapTo(0f)
        sheen.snapTo(1f)
        coroutineScope {
            launch { swing.animateTo(1f, tween(SWING_MILLIS, easing = LinearEasing)) }
            launch { sheen.animateTo(SHEEN_RESTING_ALPHA, tween(SHEEN_MILLIS, easing = CssEase)) }
            launch { logoFloat.animateTo(1f, tween(LOGO_MILLIS, easing = VelvetMotion.standardEasing)) }
        }
    }

    private suspend fun leave() {
        coroutineScope {
            launch { presence.animateTo(0f, tween(RELEASE_MILLIS, easing = VelvetMotion.standardEasing)) }
            launch { logoFloat.animateTo(0f, tween(LOGO_MILLIS, easing = VelvetMotion.standardEasing)) }
        }
    }
}

/**
 * The sheen: white at 28% fading to nothing 42% of the way along a line at 110 degrees, leaning 40 degrees back for
 * every step of travel ([dx]) so that it starts on the side the card came from.
 */
private fun sheenBrush(width: Float, height: Float, dx: Int): Brush {
    val angle = Math.toRadians((SHEEN_START_ANGLE - dx * SHEEN_LEAN_PER_TRAVEL).toDouble())
    val along = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
    val half = (abs(width * along.x) + abs(height * along.y)) / 2f
    val centre = Offset(width / 2f, height / 2f)
    return Brush.linearGradient(
        0f to Color.White.copy(alpha = SHEEN_PEAK_ALPHA),
        SHEEN_END_AT to Color.White.copy(alpha = 0f),
        1f to Color.White.copy(alpha = 0f),
        start = centre - along * half,
        end = centre + along * half,
    )
}
