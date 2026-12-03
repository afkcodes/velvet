package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker1D
import kotlin.math.abs

private const val MS_PER_SECOND = 1_000f

/**
 * Two fingers on the film pinch it ([pinch]; null for a film that takes no pinch now). From the moment the second
 * finger is down the whole touch is the pinch's, seen before everything else on the film (the initial pass) and taken
 * from it: no tap, no double tap and no level follows from it, not even from the finger left once the other lifts. A
 * touch that is already something else (a level's swipe, which has taken the finger's movement) stays that.
 */
internal fun Modifier.pinches(pinch: PinchZoom?): Modifier =
    if (pinch == null) this
    else
        pointerInput(pinch) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val fingers = awaitTwoFingers() ?: return@awaitEachGesture
                followPinch(PinchTouch(pinch, fingers, viewConfiguration.touchSlop, density))
            }
        }

private class TwoFingers(val one: PointerId, val other: PointerId)

/** Waits for a second finger; null when the first lifts, or is already moving something else, before there is one. */
private suspend fun AwaitPointerEventScope.awaitTwoFingers(): TwoFingers? {
    var event = currentEvent
    while (true) {
        val down = event.changes.filter { it.pressed }
        if (down.size > 1) return TwoFingers(down[0].id, down[1].id)
        val seen = awaitPointerEvent(PointerEventPass.Final)
        val taken = seen.changes.any { it.isConsumed && it.positionChangedIgnoreConsumed() }
        if (down.isEmpty() || taken) return null
        event = awaitPointerEvent(PointerEventPass.Initial)
    }
}

/** Shows [touch] every event until the last finger lifts, taking each from everything else on the film. */
private suspend fun AwaitPointerEventScope.followPinch(touch: PinchTouch) {
    try {
        var event = currentEvent
        touch.follow(event)
        while (event.changes.any { it.pressed }) {
            event.changes.forEach(PointerInputChange::consume)
            event = awaitPointerEvent(PointerEventPass.Initial)
            touch.follow(event)
        }
        event.changes.forEach(PointerInputChange::consume)
    } finally {
        touch.end(letGo = false)
    }
}

/** A touch of two fingers, one event after another: too little to be a pinch yet, then a pinch, then over. */
private class PinchTouch(
    private val pinch: PinchZoom,
    private val fingers: TwoFingers,
    private val slop: Float,
    private val density: Float,
) {
    private enum class Stage {
        Waiting,
        Pinching,
        Over,
    }

    private var stage = Stage.Waiting
    private var first = Float.NaN
    private val speed = VelocityTracker1D(isDataDifferential = false)

    fun follow(event: PointerEvent) {
        if (stage == Stage.Over) return
        val apart = apart(event)
        // A touch the system took (its back gesture) lifts every finger, taken before anything could see it.
        if (apart == null) return end(letGo = event.changes.none { !it.pressed && it.isConsumed })
        speed.addDataPoint(event.changes[0].uptimeMillis, apart)
        if (stage == Stage.Pinching) pinch.move(apart / first) else wait(apart)
    }

    /** Until the fingers have moved apart or together by the touch slop; from there the picture goes with them. */
    private fun wait(apart: Float) {
        if (first.isNaN()) first = apart
        if (abs(apart - first) <= slop) return
        first = apart
        stage = if (pinch.begin()) Stage.Pinching else Stage.Over
    }

    /** The touch is over for the pinch: the fingers [letGo] of the picture, or it was taken from them. */
    fun end(letGo: Boolean) {
        val pinching = stage == Stage.Pinching
        stage = Stage.Over
        if (!pinching) return
        if (!letGo) return pinch.cancel()
        val perSecond = speed.calculateVelocity()
        pinch.letGo(perSecond / density / MS_PER_SECOND, perSecond / first)
    }

    /** How far apart the two fingers are; null once either has lifted. */
    private fun apart(event: PointerEvent): Float? {
        val one = event.changes.firstOrNull { it.id == fingers.one && it.pressed }
        val other = event.changes.firstOrNull { it.id == fingers.other && it.pressed }
        if (one == null || other == null) return null
        return (one.position - other.position).getDistance().coerceAtLeast(1f)
    }
}
