package codes.afk.velvet.core.designsystem.motion

import kotlin.math.max

/**
 * How fast a finger is going, smoothed as Uta smooths it: each reading takes [take] of the instant's speed and keeps
 * [keep] of the last. In the units it is fed, per millisecond. Pure: the caller hands it the event's own time.
 */
public class FingerSpeed(private val keep: Float = Poses.SPEED_KEEP, private val take: Float = Poses.SPEED_TAKE) {
    private var at = NO_TIME
    private var last = 0f

    /** The speed so far. */
    public var speed: Float = 0f
        private set

    /** The finger has reached [distance] at [timeMs]. */
    public fun moved(distance: Float, timeMs: Long) {
        if (at == NO_TIME) {
            at = timeMs
            last = distance
            speed = 0f
            return
        }
        val elapsed = max(1L, timeMs - at)
        speed = speed * keep + (distance - last) / elapsed * take
        last = distance
        at = timeMs
    }

    private companion object {
        const val NO_TIME = Long.MIN_VALUE
    }
}
