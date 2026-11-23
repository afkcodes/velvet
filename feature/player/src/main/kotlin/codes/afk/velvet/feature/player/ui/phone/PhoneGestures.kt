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
import androidx.compose.runtime.remember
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
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.GestureUi
import codes.afk.velvet.feature.player.LevelKind
import codes.afk.velvet.feature.player.LockUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.ScreenSide
import codes.afk.velvet.feature.player.levelAfterDrag
import codes.afk.velvet.feature.player.levelKindAt
import codes.afk.velvet.feature.player.sideOf

private const val RIPPLE_MILLIS = 450
private const val RIPPLE_START_SCALE = 0.6f
private const val RIPPLE_GROWTH = 0.4f
private const val RIPPLE_ALPHA = 0.3f
private val RippleSize = 168.dp
private val HudMargin = 56.dp
private val HudGlyph = 22.dp
private val UnlockSize = 48.dp

/**
 * The touch language of the picture, drawn from [gesture] (the ViewModel keeps its state and its timing): a tap shows
 * or hides the controls, a double tap on the left or right half seeks 10 seconds back or forward (the taps after it add
 * up) with a ripple, and a vertical swipe along the left edge changes the brightness and along the right edge the
 * volume, with a small indicator.
 */
@Composable
internal fun PhoneGestureLayer(
    gesture: GestureUi?,
    levels: LevelControls,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { at -> actions.gestures.onTap(sideOf(at.x, size.width.toFloat())) },
                    onDoubleTap = { at -> actions.gestures.onDoubleTap(sideOf(at.x, size.width.toFloat())) },
                )
            }
            .pointerInput(Unit) {
                var kind: LevelKind? = null
                var start = 0f
                var travelled = 0f
                detectVerticalDragGestures(
                    onDragStart = { at ->
                        kind = levelKindAt(at.x, size.width.toFloat())
                        start = kind?.let { levels.of(it).read() } ?: 0f
                        travelled = 0f
                    },
                    onVerticalDrag = { _, delta ->
                        val swiping = kind ?: return@detectVerticalDragGestures
                        travelled += delta
                        val level = levelAfterDrag(start, travelled, size.height.toFloat())
                        levels.of(swiping).write(level)
                        actions.gestures.onLevelChange(swiping, level)
                    },
                )
            }
    ) {
        when (gesture) {
            is GestureUi.Seek -> SeekRipple(gesture)
            is GestureUi.Level -> LevelIndicator(gesture)
            null -> Unit
        }
    }
}

private fun LevelControls.of(kind: LevelKind): Level =
    when (kind) {
        LevelKind.Brightness -> brightness
        LevelKind.Volume -> volume
    }

@Composable
private fun BoxScope.SeekRipple(hint: GestureUi.Seek) {
    val ripple = remember { Animatable(0f) }
    LaunchedEffect(hint) {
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
private fun BoxScope.LevelIndicator(hud: GestureUi.Level) {
    val brightness = hud.kind == LevelKind.Brightness
    val label = stringResource(if (brightness) R.string.player_brightness else R.string.player_volume)
    Column(
        Modifier.align(if (brightness) Alignment.CenterStart else Alignment.CenterEnd)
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
            if (brightness) RemixIcon.Brightness else RemixIcon.Audio,
            null,
            Modifier.size(HudGlyph),
            active = true,
        )
        BasicText("${hud.percent}%", style = VelvetTheme.typography.meta)
    }
}

/**
 * Fills the screen while it is locked: a tap shows the hint (the ViewModel keeps it for a moment) and holding the
 * unlock button for a second unlocks; nothing else does anything.
 */
@Composable
internal fun LockedLayer(lock: LockUi, actions: PlayerActions, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { actions.controls.onToggleControls() } }
            .testTag("player:locked")
    ) {
        if (lock.hintVisible) {
            Box(
                Modifier.align(Alignment.CenterStart)
                    .padding(horizontal = HudMargin)
                    .size(UnlockSize)
                    .glassOverVideo(VelvetShapes.circle)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                actions.controls.onUnlockPressed()
                                tryAwaitRelease()
                                actions.controls.onUnlockReleased()
                            }
                        )
                    }
                    .testTag("player:unlock"),
                contentAlignment = Alignment.Center,
            ) {
                VelvetIcon(
                    RemixIcon.LockOpen,
                    stringResource(R.string.player_unlock),
                    Modifier.size(HudGlyph),
                    active = lock.unlocking,
                )
            }
        }
    }
}
