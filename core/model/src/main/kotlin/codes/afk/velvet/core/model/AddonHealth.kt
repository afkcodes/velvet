package codes.afk.velvet.core.model

import java.time.Duration as JavaDuration
import java.time.Instant
import kotlin.time.Duration

/**
 * One request that was sent to an add-on: when, whether it answered, and how long that took. Nothing here is secret.
 */
public data class AddonCall(val at: Instant, val answered: Boolean, val elapsed: Duration)

/**
 * What the recent calls say about an add-on, for its own page. [connected] is whether the latest call was answered
 * (null when it was never asked); [lastAnswerAt] and [lastAnswerTook] are about the latest call that was answered.
 * [answeredPercent] and [usualAnswer] (the median time of an answer) cover the last [HEALTH_WINDOW_DAYS] days and are
 * null when there was no call in them.
 */
public data class AddonHealth(
    val connected: Boolean?,
    val lastAnswerAt: Instant?,
    val lastAnswerTook: Duration?,
    val answeredPercent: Int?,
    val usualAnswer: Duration?,
) {
    public companion object {
        /** Nothing is known: the add-on was never asked. */
        public val Unknown: AddonHealth = AddonHealth(null, null, null, null, null)
    }
}

/** The days a health summary looks back over. */
public const val HEALTH_WINDOW_DAYS: Long = 7

private const val PERCENT = 100.0

/** Summarises these calls (in any order) as of [now]. */
public fun List<AddonCall>.health(now: Instant): AddonHealth {
    if (isEmpty()) return AddonHealth.Unknown
    val latest = maxBy { it.at }
    val latestAnswered = filter { it.answered }.maxByOrNull { it.at }
    val windowStart = now.minus(JavaDuration.ofDays(HEALTH_WINDOW_DAYS))
    val recent = filter { it.at >= windowStart }
    val answers = recent.filter { it.answered }.map { it.elapsed }.sorted()
    return AddonHealth(
        connected = latest.answered,
        lastAnswerAt = latestAnswered?.at,
        lastAnswerTook = latestAnswered?.elapsed,
        answeredPercent = if (recent.isEmpty()) null else Math.round(answers.size * PERCENT / recent.size).toInt(),
        usualAnswer = answers.takeIf { it.isNotEmpty() }?.let { it[it.size / 2] },
    )
}
