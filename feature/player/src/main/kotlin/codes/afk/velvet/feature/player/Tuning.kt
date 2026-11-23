package codes.afk.velvet.feature.player

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

internal const val NORMAL_SPEED = 1f

/** The playback speeds the viewer can choose, slowest first. */
internal val SPEEDS: List<Float> = listOf(0.5f, 0.75f, NORMAL_SPEED, 1.25f, 1.5f, 2f)

/** The audio and subtitle delays move in steps of this many milliseconds. */
internal const val DELAY_STEP_MS = 10

/** No delay goes further than this either way: beyond it the film is simply out of sync. */
internal const val MAX_DELAY_MS = 5_000

private const val MS_PER_MINUTE = 60_000L
private const val QUARTER_HOUR = 15
private const val HALF_HOUR = 30
private const val HOUR = 60
private const val MINUS = '−'

/** [delayMs] moved by [steps] of [DELAY_STEP_MS] and held inside [MAX_DELAY_MS]. */
internal fun delayAfter(delayMs: Int, steps: Int): Int =
    (delayMs + steps * DELAY_STEP_MS).coerceIn(-MAX_DELAY_MS, MAX_DELAY_MS)

/** "0 ms", "+120 ms", "−40 ms" (a true minus sign). */
internal fun delayLabel(delayMs: Int): String =
    when {
        delayMs > 0 -> "+$delayMs ms"
        delayMs < 0 -> "$MINUS${abs(delayMs)} ms"
        else -> "0 ms"
    }

/** "1×", "1.25×", "0.5×". */
internal fun speedLabel(speed: Float): String =
    String.format(Locale.ROOT, "%.2f", speed).trimEnd('0').trimEnd('.') + "×"

/** How long a timed sleep timer runs; null for the choices that are not a time. */
internal fun SleepChoice.durationMs(): Long? =
    when (this) {
        SleepChoice.Minutes15 -> QUARTER_HOUR * MS_PER_MINUTE
        SleepChoice.Minutes30 -> HALF_HOUR * MS_PER_MINUTE
        SleepChoice.Minutes60 -> HOUR * MS_PER_MINUTE
        SleepChoice.Off,
        SleepChoice.EndOfEpisode -> null
    }

/** Whole minutes left, rounded up, so the last minute still reads "1". */
internal fun minutesLeft(remainingMs: Long): Int = ceil(remainingMs.coerceAtLeast(0) / MS_PER_MINUTE.toDouble()).toInt()
