package codes.afk.velvet.core.data

import app.cash.turbine.test
import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.CatalogKey
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Home loads only the catalogs near the viewer, a few at a time, as each one's freshness allows. A live add-on with
 * twenty catalogs that each say "two minutes" (cacheMaxAge 120, staleRevalidate 240, staleError 480) is the case: it
 * used to have all twenty asked for, and read, at once whenever Home came back after two minutes. Requests are counted
 * at the add-on's server; the clock is the test's.
 */
internal class CatalogNearTest : CatalogTestBase() {
    private val live by lazy { addon("live", *Array(CATALOGS) { "c$it" }) }

    private fun catalog(row: Int): CatalogKey = key(live, "c$row")

    private fun path(row: Int) = "/live/catalog/movie/c$row.json"

    /** The catalogs within two rows of [row], nearest first, as Home says them when focus is on that row. */
    private fun around(row: Int): List<CatalogKey> =
        listOf(row, row - 1, row + 1, row - 2, row + 2).filter { it in 0 until CATALOGS }.map(::catalog)

    private fun serveAll() {
        install(live)
        repeat(CATALOGS) { row ->
            harness.route(path(row), catalogJson("t$row", freshness = freshnessJson(MAX_AGE, REVALIDATE, ERROR)))
        }
    }

    private suspend fun cacheRow(row: Int, age: kotlin.time.Duration) =
        cache(live, "t$row", age = age, freshness = LiveFreshness, catalogId = "c$row")

    @Test
    fun `with focus on row 1 of 20, only rows 0 to 3 are asked for`() = runBlocking {
        serveAll()

        repository.homeRows(MutableStateFlow(around(1))).test {
            val done = awaitMatching { !it.isRefreshing && it.ids().size == 4 }

            assertEquals((0..3).map(::path).toSet(), harness.requested.toSet())
            assertEquals(4, harness.requested.size)
            assertEquals("the rows further down wait for focus", 16, done.rows.count { it.isWaiting })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `moving focus down asks for the next rows one by one`() = runBlocking {
        serveAll()
        val near = MutableStateFlow(around(1))

        repository.homeRows(near).test {
            awaitMatching { !it.isRefreshing && it.ids().size == 4 }
            near.value = around(2)
            awaitMatching { !it.isRefreshing && it.ids().size == 5 }
            near.value = around(3)
            awaitMatching { !it.isRefreshing && it.ids().size == 6 }

            assertEquals((0..3).map(::path).toSet(), harness.requested.take(4).toSet())
            assertEquals(listOf(path(4), path(5)), harness.requested.drop(4))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `with every row near and due, at most two are asked for at a time, the nearest first`() = runBlocking {
        install(live)
        repeat(CATALOGS) { harness.stall(path(it)) }

        repository.homeRows(MutableStateFlow((0 until CATALOGS).map(::catalog))).test {
            withTimeout(REQUESTS_SEEN_WITHIN) { while (harness.requested.size < MAX_CATALOGS_REFRESHING) delay(POLL) }
            // Well within the catalogs' timeout: the two asked for are still out, and nothing else is.
            delay(STILL_OUT)

            assertEquals(setOf(path(0), path(1)), harness.requested.toSet())
            assertEquals(MAX_CATALOGS_REFRESHING, harness.requested.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `coming back within the add-on's two minutes asks nothing, after them only the rows near`() = runBlocking {
        serveAll()
        val near = MutableStateFlow(around(0))
        repository.homeRows(near).test {
            awaitMatching { !it.isRefreshing && it.ids().size == 3 }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(3, harness.requested.size)

        harness.clock.advanceBy(100.seconds)
        repository.homeRows(near).test {
            val back = awaitItem()
            assertEquals(3, back.ids().size)
            assertFalse(back.isRefreshing)
            delay(STILL_OUT)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("fresh for two minutes: nobody is asked", 3, harness.requested.size)

        harness.clock.advanceBy(60.seconds)
        repository.homeRows(near).test {
            val stale = awaitItem()
            assertEquals("a stale page shows at once", 3, stale.ids().size)
            assertTrue("and is refreshed behind it", stale.isRefreshing)
            awaitMatching { !it.isRefreshing }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(6, harness.requested.size)
        assertEquals((0..2).map(::path).toSet(), harness.requested.drop(3).toSet())
    }

    @Test
    fun `a far row too old to show waits, and is asked for only once focus comes near`() = runBlocking {
        serveAll()
        cacheRow(10, age = 1.hours)
        val near = MutableStateFlow(around(0))

        repository.homeRows(near).test {
            val far = awaitMatching { !it.isRefreshing }.rows.first { it.source.catalog == catalog(10) }
            assertTrue(far.isWaiting)
            assertFalse(path(10) in harness.requested)

            near.value = around(10)
            awaitMatching { rows -> rows.rows.any { it.source.catalog == catalog(10) && !it.isWaiting } }
            assertTrue(path(10) in harness.requested)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a row that did not change is the very same row when another one lands`() = runBlocking {
        serveAll()
        cacheRow(15, age = 10.seconds)
        cacheRow(16, age = 10.seconds)

        repository.homeRows(MutableStateFlow(around(0))).test {
            val before = awaitItem()
            val after = awaitMatching { !it.isRefreshing }

            assertTrue(after.ids().size > before.ids().size)
            val far = { rows: HomeRows -> rows.rows.first { it.source.catalog == catalog(15) } }
            assertSame("a far row is not read or rebuilt again", far(before), far(after))
            cancelAndIgnoreRemainingEvents()
        }
    }

    private companion object {
        const val CATALOGS = 20
        const val MAX_AGE = 120L
        const val REVALIDATE = 240L
        const val ERROR = 480L
        val LiveFreshness = CacheFreshness(MAX_AGE.seconds, REVALIDATE.seconds, ERROR.seconds)
        const val POLL = 10L
        const val REQUESTS_SEEN_WITHIN = 2_000L
        const val STILL_OUT = 200L
    }
}
