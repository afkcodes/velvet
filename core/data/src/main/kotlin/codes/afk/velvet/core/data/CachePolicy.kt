package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.Cached
import java.time.Duration as JavaDuration
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toKotlinDuration

/** What to do with a cached response, from its age and the freshness the add-on sent. */
internal enum class CacheState {
    /** Within `cacheMaxAge`: show it, ask nobody. */
    Fresh,

    /** Past `cacheMaxAge` but within `staleRevalidate`: show it while a new one is fetched behind it. */
    Stale,

    /** Too old to show without a new answer; it is shown only if fetching fails within `staleError`. */
    Expired,
}

/** What to assume for a freshness field an add-on did not send. */
internal data class CacheDefaults(val maxAge: Duration, val staleRevalidate: Duration, val staleError: Duration) {
    companion object {
        val Catalog = CacheDefaults(maxAge = 30.minutes, staleRevalidate = 1.days, staleError = 7.days)
        /** Manifests carry no freshness of their own; one fetched within the hour isn't fetched again on app start. */
        val Manifest = CacheDefaults(maxAge = 1.hours, staleRevalidate = Duration.ZERO, staleError = Duration.ZERO)
        val Meta = CacheDefaults(maxAge = 6.hours, staleRevalidate = 1.days, staleError = 7.days)
    }
}

/**
 * The state of this entry at [now]. An entry from the future (the clock went back) can't be trusted:
 * [CacheState.Expired].
 */
internal fun Cached<*>.state(now: Instant, defaults: CacheDefaults): CacheState {
    val age = ageAt(now) ?: return CacheState.Expired
    val maxAge = freshness.maxAge ?: defaults.maxAge
    val revalidate = freshness.staleRevalidate ?: defaults.staleRevalidate
    return when {
        age < maxAge -> CacheState.Fresh
        age < maxAge + revalidate -> CacheState.Stale
        else -> CacheState.Expired
    }
}

/** Whether this entry may be shown at [now] because fetching a new one failed (`staleError`). */
internal fun Cached<*>.usableOnError(now: Instant, defaults: CacheDefaults): Boolean {
    val age = ageAt(now) ?: return false
    return age < (freshness.maxAge ?: defaults.maxAge) + (freshness.staleError ?: defaults.staleError)
}

private fun Cached<*>.ageAt(now: Instant): Duration? =
    JavaDuration.between(fetchedAt, now).takeUnless { it.isNegative }?.toKotlinDuration()
