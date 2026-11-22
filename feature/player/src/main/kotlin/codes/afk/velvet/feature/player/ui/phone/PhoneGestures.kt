package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.fog.glassOverVideo
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PhoneCircleIconButton
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.ScreenSide
import codes.afk.velvet.feature.player.SeekHint
import codes.afk.velvet.feature.player.levelAfterDrag
import codes.afk.velvet.feature.player.nextSeekHint
import codes.afk.velvet.feature.player.percentOf
import codes.afk.velvet.feature.player.seekDeltaMs
import codes.afk.velvet.feature.player.sideOf
import kotlinx.coroutines.delay

private const val HINT_MILLIS = 700L
private const val HUD_MILLIS = 900L
private const val RIPPLE_MILLIS = 450
private const val RIPPLE_START_SCALE = 0.6f
private const val RIPPLE_GROWTH = 0.4f
private const val RIPPLE_ALPHA = 0.3f
private val RippleSize = 168.dp
private val HudMargin = 56.dp
private val HudGlyph = 22.dp

/** What a vertical swipe is changing, and how far it has got. */
private data class LevelHud(val brightness: Boolean, val percent: Int)

/**
 * The touch language of the picture: a tap shows or hides the controls, a double tap on the left or right half seeks 10
 * seconds back or forward (more taps add up) with a ripple, and a vertical swipe changes the brightness on the left
 * half and the volume on the right, with a small indicator. The ripple and the indicator are ephemeral: they live here
 * and fade by themselves.
 */
@Composable
internal fun PhoneGestureLayer(levels: LevelControls, actions: PlayerActions, modifier: Modifier = Modifier) {
    var hint by remember { mutableStateOf<SeekHint?>(null) }
    var taps by remember { mutableIntStateOf(0) }
    var hud by remember { mutableStateOf<LevelHud?>(null) }
    LaunchedEffect(taps) {
        if (taps == 0) return@LaunchedEffect
        delay(HINT_MILLIS)
        hint = null
    }
    LaunchedEffect(hud) {
        if (hud == null) return@LaunchedEffect
        delay(HUD_MILLIS)
        hud = null
    }
    Box(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { actions.controls.onToggleControls() },
                    onDoubleTap = { at ->
                        val side = sideOf(at.x, size.width.toFloat())
                        actions.transport.onSeekBy(seekDeltaMs(side))
                        hint = nextSeekHint(hint, side)
                        taps++
                    },
                )
            }
            .pointerInput(Unit) {
                var brightness = true
                var start = 0f
                var travelled = 0f
                detectVerticalDragGestures(
                    onDragStart = { at ->
                        brightness = sideOf(at.x, size.width.toFloat()) == ScreenSide.Left
                        start = (if (brightness) levels.brightness else levels.volume).read()
                        travelled = 0f
                    },
                    onVerticalDrag = { _, delta ->
                        travelled += delta
                        val level = levelAfterDrag(start, travelled, size.height.toFloat())
                        (if (brightness) levels.brightness else levels.volume).write(level)
                        hud = LevelHud(brightness, percentOf(level))
                    },
                )
            }
    ) {
        hint?.let { SeekRipple(it, taps) }
        hud?.let { LevelIndicator(it) }
    }
}

@Composable
private fun BoxScope.SeekRipple(hint: SeekHint, taps: Int) {
    val ripple = remember { Animatable(0f) }
    LaunchedEffect(taps) {
        ripple.snapTo(0f)
        ripple.animateTo(1f, tween(RIPPLE_MILLIS))
    }
    val left = hint.side == ScreenSide.Left
    val description = stringResource(R.string.player_seek_seconds, hint.seconds)
    Box(
        Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
            .padding(horizontal = VelvetSpacing.xl)
            .semantics { contentDescription = description }
            .testTag("player:seek-hint"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(RippleSize)
                .graphicsLayer {
                    scaleX = RIPPLE_START_SCALE + RIPPLE_GROWTH * ripple.value
                    scaleY = scaleX
                    alpha = RIPPLE_ALPHA * (1f - ripple.value)
                }
                .background(Color.White, VelvetShapes.circle)
        )
        Column(
            Modifier.glassOverVideo(VelvetShapes.pill)
                .padding(horizontal = VelvetSpacing.lg, vertical = VelvetSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VelvetIcon(if (left) RemixIcon.SeekBack else RemixIcon.SeekForward, null, Modifier.size(HudGlyph))
            BasicText(description, style = VelvetTheme.typography.meta)
        }
    }
}

@Composable
private fun BoxScope.LevelIndicator(hud: LevelHud) {
    val label = stringResource(if (hud.brightness) R.string.player_brightness else R.string.player_volume)
    Column(
        Modifier.align(if (hud.brightness) Alignment.CenterStart else Alignment.CenterEnd)
            .padding(horizontal = HudMargin)
            .glassOverVideo(VelvetShapes.pill)
            .padding(horizontal = VelvetSpacing.lg, vertical = VelvetSpacing.md)
            .semantics { contentDescription = "$label ${hud.percent}%" }
            .testTag("player:level-hud"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xs),
    ) {
        // The indicator shows only while a finger drags the level, so the control it names is active.
        VelvetIcon(
            if (hud.brightness) RemixIcon.Brightness else RemixIcon.Audio,
            null,
            Modifier.size(HudGlyph),
            active = true,
        )
        BasicText("${hud.percent}%", style = VelvetTheme.typography.meta)
    }
}

/** Fills the screen while it is locked: a tap says how to get out (the unlock button), nothing else does anything. */
@Composable
internal fun LockedLayer(onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    var showUnlock by remember { mutableStateOf(false) }
    LaunchedEffect(showUnlock) {
        if (!showUnlock) return@LaunchedEffect
        delay(UNLOCK_VISIBLE_MILLIS)
        showUnlock = false
    }
    Box(
        modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { showUnlock = true } }.testTag("player:locked")
    ) {
        if (showUnlock) {
            PhoneCircleIconButton(
                RemixIcon.LockOpen,
                stringResource(R.string.player_unlock),
                onUnlock,
                Modifier.align(Alignment.CenterStart).padding(horizontal = HudMargin).testTag("player:unlock"),
            )
        }
    }
}

private const val UNLOCK_VISIBLE_MILLIS = 2_500L
