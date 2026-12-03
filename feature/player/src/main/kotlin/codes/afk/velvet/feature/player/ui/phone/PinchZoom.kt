package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.rememberReducedMotion
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.PictureZoom
import codes.afk.velvet.feature.player.passesSnap
import codes.afk.velvet.feature.player.pinchProgress
import codes.afk.velvet.feature.player.pinchSettlesOn
import codes.afk.velvet.feature.player.pinchTravel
import codes.afk.velvet.feature.player.pinchVelocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How long the picture waits where a pinch left it for the state to say so, before it stands as the state does say. */
private const val STATE_WAIT_MILLIS = 500L

/**
 * A pinch on the film: holds the picture between Fit and Fill with the fingers ([PictureZoom]), and as they let go sets
 * the one it is nearer, or the one they were flicking to, as the viewer's picture fit ([choose], the same choice the
 * Fit menu sets), settling there on [motion]. [tick] is felt each time the picture passes half way.
 *
 * Once settled it waits for [fit], the state's, to be what was chosen before it lets go of the picture, so the picture
 * never shows the old fit for a frame in between.
 */
@Stable
internal class PinchZoom(
    private val zoom: PictureZoom,
    private val scope: CoroutineScope,
    private val choose: (PictureFit) -> Unit,
    private val motion: AnimationSpec<Float>,
    private val tick: () -> Unit,
) {
    /** The viewer's fit, as the state has it. */
    var fit: PictureFit by mutableStateOf(PictureFit.Fit)

    private var settling: Job? = null
    private var start = 0f
    private var travel = 1f

    /** Fingers begin to pinch: takes the picture where it stands. False when Fill would not draw it any larger. */
    fun begin(): Boolean {
        travel = pinchTravel(zoom.reach) ?: return false
        settling?.cancel()
        start = if (zoom.isHeld) zoom.progress else end(fit)
        zoom.hold(start)
        return true
    }

    /** The fingers are [spread] times as far apart as when the pinch began. */
    fun move(spread: Float) = goTo(pinchProgress(start, spread, travel))

    /** The fingers let go, parting at [speed] dp a millisecond ([spreadPerSecond] of their first distance a second). */
    fun letGo(speed: Float, spreadPerSecond: Float) {
        val chosen = pinchSettlesOn(zoom.progress, speed)
        if (chosen != fit) choose(chosen)
        settle(chosen, pinchVelocity(start, spreadPerSecond, travel))
    }

    /** The pinch was taken away (the system's back, a menu opening): the picture goes back to its fit. */
    fun cancel() = settle(fit, velocity = 0f)

    /** Lets go of the picture at once (the picture-in-picture window). */
    fun drop() {
        settling?.cancel()
        zoom.release()
    }

    private fun settle(to: PictureFit, velocity: Float) {
        settling?.cancel()
        settling = scope.launch {
            val handed = velocity.coerceIn(-MOST_HANDED, MOST_HANDED)
            animate(zoom.progress, end(to), handed, motion) { value, _ -> goTo(value) }
            withTimeoutOrNull(STATE_WAIT_MILLIS) { snapshotFlow { fit }.first { it == to } }
            zoom.release()
        }
    }

    private fun goTo(progress: Float) {
        val from = zoom.progress
        zoom.hold(progress)
        if (passesSnap(from, zoom.progress)) tick()
    }

    private fun end(fit: PictureFit): Float = if (fit == PictureFit.Fill) 1f else 0f

    private companion object {
        /** The most speed a settle takes from the fingers, in whole ways a second. */
        const val MOST_HANDED = 12f
    }
}

/**
 * The pinch over the film whose picture [zoom] holds, for the viewer's [fit], setting it through [choose]. It settles
 * on the feel the picture eases on elsewhere (`Feels.Nav`, critically damped), or at once with animations off.
 */
@Composable
internal fun rememberPinchZoom(zoom: PictureZoom, fit: PictureFit, choose: (PictureFit) -> Unit): PinchZoom {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val still = rememberReducedMotion()
    val latest = rememberUpdatedState(choose)
    val pinch =
        remember(zoom, scope, haptics, still) {
            val motion: AnimationSpec<Float> = if (still) snap() else Feels.Nav.progress()
            PinchZoom(zoom, scope, { latest.value(it) }, motion, haptics::snapTick)
        }
    SideEffect { pinch.fit = fit }
    return pinch
}

/** The haptic Play carries: the platform's lighter `SegmentTick` was sent and played on the POCO, and not felt. */
private fun HapticFeedback.snapTick() = performHapticFeedback(HapticFeedbackType.LongPress)
