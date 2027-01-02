package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.overFill
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.GestureUi
import codes.afk.velvet.feature.player.LevelKind
import codes.afk.velvet.feature.player.LockUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.ScreenSide
import codes.afk.velvet.feature.player.UNLOCK_HOLD_MILLIS
import codes.afk.velvet.feature.player.levelAfterDrag
import codes.afk.velvet.feature.player.levelKindAt
import codes.afk.velvet.feature.player.sideOf
import codes.afk.velvet.feature.player.ui.fading
import kotlin.math.abs

/** A swipe drives a level only when it sets off at least this much more up or down than sideways. */
private const val UPRIGHT = 1.5f

// `.hud`: 48 x 176, 44 in from its edge, padding 10, its glyph 20 over a 6 dp bar and the level.
private val HudWidth = 48.dp
private val HudHeight = 176.dp
private val HudPad = 10.dp
private val HudGlyph = 20.dp
private val LevelWidth = 6.dp

// `.dtap`: 42 % of the width on the side tapped, lit from its edge (the words' ink at 14 %); the bubble 44 tall, 12
// in and 18 after.
private const val TAP_SIDE = .42f
private const val LIGHT_ALPHA = .14f
private const val LIGHT_WIDE = 1.2f
private const val LIGHT_TALL = .9f
private const val LIGHT_REACH = .7f
private val BubbleHeight = 44.dp
private val BubbleStart = 12.dp
private val BubbleEnd = 18.dp
private val BubbleGap = 8.dp
private val BubbleGlyph = 22.dp

// `.lockhint`: centred 34 from the bottom, 44 tall, 8 in and 18 after; the lock 32 in a ring 3 past it.
private val HintFoot = 34.dp
private val HintHeight = 44.dp
private val HintStart = 8.dp
private val HintEnd = 18.dp
private val HintGap = 10.dp
private val LockSize = 32.dp
private val LockGlyph = 18.dp
private const val LOCK_GROUND_ALPHA = .12f

/**
 * The touch language of the picture, drawn from the state (the ViewModel keeps its timing): a tap shows or hides the
 * controls, a double tap on a half jumps 10 seconds that way, a vertical swipe along the left edge changes the
 * brightness and along the right the volume, each with its own dark (the mock's `pl-gestures`), and two fingers [pinch]
 * the film between Fit and Fill while it can be. While locked, a tap shows only the hint, and holding it unlocks. The
 * marks and the hint count as drawn over the film ([over]).
 */
@Composable
internal fun BoxScope.TouchLayer(
    state: PlayerUiState,
    levels: LevelControls,
    actions: PlayerActions,
    pinch: PinchZoom?,
    over: OverFilm,
) {
    if (state.lock.locked) {
        Box(
            Modifier.matchParentSize()
                .pointerInput(actions) { detectTapGestures { actions.controls.onToggleControls() } }
                .testTag("player:locked")
        )
        Appearing(state.lock.takeIf { it.hintVisible }, Feels.Fade, over) { lock, shown ->
            LockHint(lock, actions, Modifier.align(Alignment.BottomCenter).fading(shown))
        }
    } else {
        // Where Android's back gesture starts, in from each side: swipes from there are left to it.
        val back = WindowInsets.systemGestures
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val edges = BackEdges(back.getLeft(density, direction), back.getRight(density, direction))
        Box(Modifier.matchParentSize().pinches(pinch).touches(levels, actions, edges))
        Appearing(state.gesture, Feels.Fade, over) { gesture, shown ->
            val fade = Modifier.fading(shown)
            when (gesture) {
                is GestureUi.Seek -> SeekHint(gesture, fade)
                is GestureUi.Level -> LevelHud(gesture, fade)
            }
        }
    }
}

/** How far in from the left and the right Android's back gesture starts, in pixels. */
private data class BackEdges(val left: Int, val right: Int)

private fun Modifier.touches(levels: LevelControls, actions: PlayerActions, edges: BackEdges): Modifier =
    pointerInput(actions) {
            detectTapGestures(
                onTap = { at -> actions.gestures.onTap(sideOf(at.x, size.width.toFloat())) },
                onDoubleTap = { at -> actions.gestures.onDoubleTap(sideOf(at.x, size.width.toFloat())) },
            )
        }
        .pointerInput(levels, actions, edges) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val width = size.width.toFloat()
                val kind = levelKindAt(down.position.x, width, edges.left.toFloat(), edges.right.toFloat())
                if (kind != null) dragLevel(down, kind, levels.of(kind), actions)
            }
        }

/**
 * A level follows the finger once the touch has moved mostly up or down: a swipe that sets off sideways (as Android's
 * back gesture does, inward from an edge) or diagonally never moves a level.
 */
private suspend fun AwaitPointerEventScope.dragLevel(
    down: PointerInputChange,
    kind: LevelKind,
    level: Level,
    actions: PlayerActions,
) {
    var upright: Boolean? = null
    var travelled = 0f
    val moved =
        awaitTouchSlopOrCancellation(down.id) { change, over ->
            if (upright == null) upright = abs(over.y) > abs(over.x) * UPRIGHT
            if (upright == true) {
                travelled = over.y
                change.consume()
            }
        }
    if (moved == null || upright != true) return
    val start = level.read()
    val height = size.height.toFloat()
    fun follow() {
        val value = levelAfterDrag(start, travelled, height)
        level.write(value)
        actions.gestures.onLevelChange(kind, value)
    }
    follow()
    verticalDrag(moved.id) { change ->
        travelled += change.positionChange().y
        follow()
        change.consume()
    }
}

private fun LevelControls.of(kind: LevelKind): Level =
    when (kind) {
        LevelKind.Brightness -> brightness
        LevelKind.Volume -> volume
    }

/** The jump so far ("+20 s") in a bubble of its own dark, over a light from the edge of the side tapped. */
@Composable
private fun BoxScope.SeekHint(hint: GestureUi.Seek, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val forward = hint.side == ScreenSide.Right
    val words = stringResource(if (forward) R.string.player_jump_forward else R.string.player_jump_back, hint.seconds)
    Box(
        modifier
            .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
            .fillMaxWidth(TAP_SIDE)
            .fillMaxHeight()
            .edgeLight(forward, colors.onScrim.copy(alpha = LIGHT_ALPHA))
            .semantics { contentDescription = words }
            .testTag("player:seek-hint"),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(BubbleHeight).overFill(hairline = true).padding(start = BubbleStart, end = BubbleEnd),
            horizontalArrangement = Arrangement.spacedBy(BubbleGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VelvetIcon(
                if (forward) VelvetGlyph.Forward10 else VelvetGlyph.Replay10,
                null,
                Modifier.size(BubbleGlyph),
                tint = colors.onScrim,
            )
            BasicText(words, style = VelvetTheme.type.button, color = { colors.onScrim })
        }
    }
}

/** `radial-gradient(120% 90% at 100% 50%, light, clear 70%)`: an ellipse of [glow] from the edge's middle. */
private fun Modifier.edgeLight(fromRight: Boolean, glow: Color): Modifier = drawWithCache {
    val tall = size.height * LIGHT_TALL
    val wide = size.width * LIGHT_WIDE
    val edge = Offset(if (fromRight) size.width else 0f, size.height / 2f)
    val light = Brush.radialGradient(0f to glow, LIGHT_REACH to glow.copy(alpha = 0f), center = edge, radius = tall)
    onDrawBehind {
        scale(wide / tall, 1f, pivot = edge) {
            drawRect(light, Offset(edge.x - tall, 0f), Size(tall * 2f, size.height))
        }
    }
}

/** The brightness (left) or volume (right) being changed: its glyph, a bar filled to the level, and the number. */
@Composable
private fun BoxScope.LevelHud(hud: GestureUi.Level, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val brightness = hud.kind == LevelKind.Brightness
    val name = stringResource(if (brightness) R.string.player_brightness else R.string.player_volume)
    Column(
        modifier
            .align(if (brightness) Alignment.CenterStart else Alignment.CenterEnd)
            .padding(horizontal = EdgeStart)
            .size(HudWidth, HudHeight)
            .overFill(hairline = true)
            .padding(vertical = HudPad)
            .semantics { contentDescription = "$name ${hud.percent}%" }
            .testTag("player:level-hud"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(HudPad),
    ) {
        VelvetIcon(
            if (brightness) VelvetGlyph.Brightness else VelvetGlyph.Volume,
            null,
            Modifier.size(HudGlyph),
            tint = colors.onScrim,
        )
        Box(Modifier.weight(1f).width(LevelWidth).levelBar(hud.percent / PERCENT, colors))
        BasicText(hud.percent.toString(), style = VelvetTheme.type.status, color = { colors.onScrim })
    }
}

private const val PERCENT = 100f

/** The level as a bar filled from its foot in the accent (it shows a level) over the track over a picture. */
private fun Modifier.levelBar(level: Float, colors: VelvetColorScheme): Modifier = drawWithCache {
    val corner = CornerRadius(size.width / 2f)
    val filled = size.height * level.coerceIn(0f, 1f)
    onDrawBehind {
        drawRoundRect(colors.trackOnPicture, cornerRadius = corner)
        drawRoundRect(colors.accent, Offset(0f, size.height - filled), Size(size.width, filled), corner)
    }
}

/**
 * "Hold to unlock": the lock in its ring, which fills over the hold ([UNLOCK_HOLD_MILLIS], at an even pace, as the time
 * it measures) and falls back on Uta's `Press` when the finger lets go early.
 */
@Composable
private fun LockHint(lock: LockUi, actions: PlayerActions, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val held = remember { Animatable(0f) }
    LaunchedEffect(lock.unlocking) {
        if (lock.unlocking) held.animateTo(1f, tween(UNLOCK_HOLD_MILLIS.toInt(), easing = LinearEasing))
        else held.animateTo(0f, Feels.Press.progress())
    }
    Row(
        modifier
            .padding(bottom = HintFoot)
            .height(HintHeight)
            .overFill(hairline = true)
            .padding(start = HintStart, end = HintEnd)
            .pointerInput(actions) {
                detectTapGestures(
                    onPress = {
                        actions.controls.onUnlockPressed()
                        tryAwaitRelease()
                        actions.controls.onUnlockReleased()
                    }
                )
            }
            .testTag("player:unlock"),
        horizontalArrangement = Arrangement.spacedBy(HintGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(LockSize).ring(RingSpec.Lock, colors) { held.value }, Alignment.Center) {
            Box(Modifier.size(LockSize).lockGround(colors.onScrim.copy(alpha = LOCK_GROUND_ALPHA)), Alignment.Center) {
                VelvetIcon(VelvetGlyph.Lock, null, Modifier.size(LockGlyph), active = true, tint = colors.onScrim)
            }
        }
        BasicText(
            stringResource(R.string.player_hold_to_unlock),
            style = VelvetTheme.type.meta,
            color = { colors.onScrim },
        )
    }
}

/** `.gc2`: the lock's own small circle, the words' ink at 12 %. */
private fun Modifier.lockGround(ground: Color): Modifier = drawBehind { drawCircle(ground) }
