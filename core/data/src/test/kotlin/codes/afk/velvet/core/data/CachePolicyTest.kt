package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.Cached
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CachePolicyTest {
    private val fetchedAt = Instant.parse("2026-11-22T10:00:00Z")
    private val defaults = CacheDefaults(maxAge = 30.minutes, staleRevalidate = 2.hours, staleError = 10.hours)

    private fun cached(freshness: CacheFreshness) = Cached(Unit, fetchedAt, freshness)

    private fun sent(maxAge: Duration?, revalidate: Duration? = null, error: Duration? = null) =
        cached(CacheFreshness(maxAge, revalidate, error))

    private fun stateAfter(age: Duration, entry: Cached<Unit>) =
        entry.state(fetchedAt.plusSeconds(age.inWholeSeconds), defaults)

    @Test
    fun `an entry is fresh until the add-on's maxAge has passed`() {
        val entry = sent(maxAge = 10.minutes)

        assertEquals(CacheState.Fresh, stateAfter(0.seconds, entry))
        assertEquals(CacheState.Fresh, stateAfter(9.minutes, entry))
        assertEquals(CacheState.Stale, stateAfter(10.minutes, entry))
    }

    @Test
    fun `after maxAge it may be shown for the staleRevalidate time while a new one is fetched`() {
        val entry = sent(maxAge = 10.minutes, revalidate = 5.minutes)

        assertEquals(CacheState.Stale, stateAfter(14.minutes, entry))
        assertEquals(CacheState.Expired, stateAfter(15.minutes, entry))
    }

    @Test
    fun `a maxAge of zero is never fresh`() {
        assertEquals(CacheState.Stale, stateAfter(0.seconds, sent(maxAge = 0.seconds, revalidate = 1.minutes)))
    }

    @Test
    fun `what the add-on did not say comes from the defaults`() {
        val entry = cached(CacheFreshness.Unspecified)

        assertEquals(CacheState.Fresh, stateAfter(29.minutes, entry))
        assertEquals(CacheState.Stale, stateAfter(30.minutes, entry))
        assertEquals(CacheState.Stale, stateAfter(2.hours + 29.minutes, entry))
        assertEquals(CacheState.Expired, stateAfter(2.hours + 30.minutes, entry))
    }

    @Test
    fun `a field the add-on sent replaces only its own default`() {
        val entry = sent(maxAge = 1.minutes)

        assertEquals(CacheState.Stale, stateAfter(1.hours, entry))
        assertEquals(CacheState.Expired, stateAfter(2.hours + 1.minutes, entry))
    }

    @Test
    fun `a clock that went backwards expires the entry`() {
        val entry = sent(maxAge = 1.hours)

        assertEquals(CacheState.Expired, entry.state(fetchedAt.minusSeconds(1), defaults))
    }

    @Test
    fun `an expired entry still serves when fetching fails within staleError`() {
        val entry = sent(maxAge = 10.minutes, revalidate = 1.minutes, error = 1.hours)

        assertTrue(entry.usableOnError(fetchedAt.plusSeconds(69 * 60), defaults))
        assertFalse(entry.usableOnError(fetchedAt.plusSeconds(70 * 60), defaults))
    }

    @Test
    fun `staleError defaults when the add-on sent none`() {
        val entry = sent(maxAge = 10.minutes)

        assertTrue(entry.usableOnError(fetchedAt.plusSeconds(10 * 60 + 10 * 3600 - 1), defaults))
        assertFalse(entry.usableOnError(fetchedAt.plusSeconds(10 * 60 + 10 * 3600), defaults))
    }

    @Test
    fun `an entry from the future is not usable on error`() {
        assertFalse(sent(maxAge = 1.hours).usableOnError(fetchedAt.minusSeconds(1), defaults))
    }
}
