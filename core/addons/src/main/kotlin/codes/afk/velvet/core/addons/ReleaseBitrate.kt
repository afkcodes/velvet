package codes.afk.velvet.core.addons

import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

// How much a release asks of the connection: its size over the video's runtime, and whether the speed the connection
// sustains carries it.

/**
 * The share of the connection's sustained speed a release may need and still play smoothly: the rest is headroom for
 * the dips every connection has, and for the moments a scene needs more than the average.
 */
private const val FIT_SHARE = 0.75

private const val BITS_PER_BYTE = 8.0

/** "109 min", "49 min", "2h 3min", "1 hr 49 min", "1h30m". */
private val HoursAndMinutes =
    Regex("""^\s*(?:(\d+)\s*h(?:ours?|rs?)?)?\s*(?:(\d+)\s*m(?:in(?:ute)?s?)?)?\s*$""", RegexOption.IGNORE_CASE)

/** A bare number: minutes, as add-ons that write only the number mean. */
private val BareMinutes = Regex("""^\s*(\d+)\s*$""")

/**
 * The length of a video as an add-on writes its runtime ("109 min", "2h 3min", "90"); null when it is missing, zero or
 * written some other way.
 */
public fun runtimeOf(text: String?): Duration? {
    if (text == null) return null
    val runtime =
        BareMinutes.matchEntire(text)?.let { it.groupValues[1].toLong().minutes }
            ?: HoursAndMinutes.matchEntire(text)
                ?.takeIf { it.groupValues[1].isNotEmpty() || it.groupValues[2].isNotEmpty() }
                ?.let { match ->
                    val (hours, minutes) = match.destructured
                    (hours.toLongOrNull() ?: 0).hours + (minutes.toLongOrNull() ?: 0).minutes
                }
    return runtime?.takeIf { it.isPositive() }
}

/**
 * A release's average bitrate in bits per second: its [sizeBytes] over the video's [runtime]. Null when either is
 * unknown.
 */
public fun bitrateOf(sizeBytes: Long?, runtime: Duration?): Long? {
    val seconds = runtime?.inWholeSeconds?.takeIf { it > 0 }
    val size = sizeBytes?.takeIf { it > 0 }
    return if (seconds == null || size == null) null else (size * BITS_PER_BYTE / seconds).roundToLong()
}

/**
 * Whether a release of [bitrateBps] plays smoothly over a connection that sustains [speedBps]: when it needs at most
 * three quarters of it. A bitrate or a speed not known counts as fitting, so nothing is held against a release for what
 * nobody said.
 */
public fun fitsConnection(bitrateBps: Long?, speedBps: Long?): Boolean =
    bitrateBps == null || speedBps == null || bitrateBps <= speedBps * FIT_SHARE
