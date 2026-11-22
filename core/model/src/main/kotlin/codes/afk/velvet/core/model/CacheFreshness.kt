package codes.afk.velvet.core.model

import java.time.Instant
import kotlin.time.Duration

/**
 * How long an add-on says a response may be cached, from the `cacheMaxAge`, `staleRevalidate` and `staleError` fields
 * of its answer. A null field means the add-on did not say.
 */
public data class CacheFreshness(
    /** Time after the response during which it is fresh and needs no new request. */
    val maxAge: Duration?,
    /** Further time during which the stale response may be shown while a new one is fetched. */
    val staleRevalidate: Duration?,
    /** Further time during which the stale response may be shown when fetching a new one fails. */
    val staleError: Duration?,
) {
    public companion object {
        /** An answer that carried no freshness fields. */
        public val Unspecified: CacheFreshness =
            CacheFreshness(maxAge = null, staleRevalidate = null, staleError = null)
    }
}

/** A response from an add-on together with the freshness the add-on sent with it. */
public data class Cacheable<out T>(val value: T, val freshness: CacheFreshness)

/** A response kept on the device: when it was fetched and how long the add-on said it stays fresh. */
public data class Cached<out T>(val value: T, val fetchedAt: Instant, val freshness: CacheFreshness)
