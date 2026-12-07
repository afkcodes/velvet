package codes.afk.velvet.core.data

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.catalogDefinition
import java.time.Instant
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Refreshing the home rows: cache first, freshness, partial failure. */
internal class CatalogRepositoryTest : CatalogTestBase() {
    @Test
    fun `a fresh cache is shown without asking the add-on`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        cache(a, "tt1", "tt2", age = 5.minutes)

        repository.homeRows().test {
            val rows = awaitItem()
            assertEquals(listOf(listOf("tt1", "tt2")), rows.ids())
            assertFalse(rows.isRefreshing)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, harness.requestsTo("/a/catalog"))
    }

    @Test
    fun `without a cache the first state is refreshing with no rows, then the rows arrive`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        route("a", "tt1", delay = 300)

        repository.homeRows().test {
            val first = awaitItem()
            assertTrue("a row waits for its titles", first.rows.single().isWaiting)
            assertTrue(first.isRefreshing)

            val done = awaitMatching { it.ids().isNotEmpty() && !it.isRefreshing }
            assertEquals(listOf(listOf("tt1")), done.ids())
            assertEquals(CatalogSource(key(a), "a", "top of a"), done.rows.single().source)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a stale cache is shown first and replaced when the add-on answers`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        cache(a, "old1", "old2", age = 1.hours)
        route("a", "new1", delay = 300)

        repository.homeRows().test {
            val cached = awaitItem()
            assertEquals(listOf(listOf("old1", "old2")), cached.ids())
            assertTrue(cached.isRefreshing)

            val refreshed = awaitMatching { !it.isRefreshing }
            assertEquals(listOf(listOf("new1")), refreshed.ids())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, harness.requestsTo("/a/catalog"))
    }

    @Test
    fun `the freshness the add-on sent decides when to ask again`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        route("a", "tt1", "tt2")
        cache(a, "tt1", age = 5.minutes, freshness = CacheFreshness(10.minutes, null, null))

        repository.homeRows().test { awaitItem().also { cancelAndIgnoreRemainingEvents() } }
        assertEquals(0, harness.requestsTo("/a/catalog"))

        harness.clock.advanceBy(6.minutes)
        repository.homeRows().test {
            awaitMatching { !it.isRefreshing && it.ids() == listOf(listOf("tt1", "tt2")) }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, harness.requestsTo("/a/catalog"))
    }

    @Test
    fun `the freshness the add-on sends with a page is stored with it`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        harness.route("/a/catalog/movie/top.json", catalogJson("tt1", freshness = freshnessJson(600, 60, 3600)))

        repository.homeRows().test {
            awaitMatching { it.ids().isNotEmpty() }
            cancelAndIgnoreRemainingEvents()
        }

        val stored = harness.database.catalogs.observeAll().first().single()
        assertEquals(CacheFreshness(600.seconds, 60.seconds, 3600.seconds), stored.page.freshness)
        assertEquals(harness.clock.instant(), stored.page.fetchedAt)
    }

    @Test
    fun `an expired cache is not shown while it is being refreshed`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        cache(a, "old", age = 3.hours, freshness = CacheFreshness(1.hours, 1.hours, 3.hours))
        route("a", "new", delay = 300)

        repository.homeRows().test {
            val first = awaitItem()
            assertTrue("a row waits for its titles", first.rows.single().isWaiting)
            assertTrue(first.isRefreshing)
            assertEquals(listOf(listOf("new")), awaitMatching { it.ids().isNotEmpty() }.ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an expired cache is shown when refreshing fails within staleError`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        cache(a, "old", age = 3.hours, freshness = CacheFreshness(1.hours, 1.hours, 3.hours))
        harness.route("/a/catalog/movie/top.json", "{}", code = 503)

        repository.homeRows().test {
            val done = awaitMatching { !it.isRefreshing && it.failures.isNotEmpty() }
            assertEquals(listOf(listOf("old")), done.ids())
            assertEquals(DomainError.Http(503), done.failures.single().error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an expired cache is dropped when refreshing fails beyond staleError`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        cache(a, "old", age = 10.hours, freshness = CacheFreshness(1.hours, 1.hours, 2.hours))
        harness.route("/a/catalog/movie/top.json", "{}", code = 503)

        repository.homeRows().test {
            val done = awaitMatching { !it.isRefreshing && it.failures.isNotEmpty() }
            assertEquals(emptyList<CatalogRow>(), done.rows)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `one add-on failing leaves the other rows and reports the failure`() = runBlocking {
        val a = addon("a", "top")
        val b = addon("b", "top")
        install(a, b)
        harness.route("/a/catalog/movie/top.json", "{}", code = 500)
        route("b", "tt9")

        repository.homeRows().test {
            val done = awaitMatching { !it.isRefreshing }
            assertEquals(listOf(listOf("tt9")), done.ids())
            assertEquals(listOf(CatalogFailure(done.failures.single().source, DomainError.Http(500))), done.failures)
            assertEquals("a", done.failures.single().source.addonName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a slow add-on does not hold up the others`() = runBlocking {
        val a = addon("a", "top")
        val b = addon("b", "top")
        install(a, b)
        harness.stall("/a/catalog/movie/top.json")
        route("b", "tt9")

        repository.homeRows().test {
            val partial = awaitMatching { it.ids().isNotEmpty() }
            assertEquals(listOf(listOf("tt9")), partial.ids())
            assertTrue("a is still being waited for", partial.isRefreshing)

            val done = awaitMatching { !it.isRefreshing }
            assertEquals(DomainError.Timeout, done.failures.single().error)
            assertEquals(listOf(listOf("tt9")), done.ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `rows follow the add-on order, not the order the answers arrive in`() = runBlocking {
        val a = addon("a", "top")
        val b = addon("b", "top")
        install(a, b)
        route("a", "tt1", delay = 300)
        route("b", "tt2")

        repository.homeRows().test {
            assertEquals(listOf(listOf("tt2")), awaitMatching { it.ids().isNotEmpty() }.ids())
            assertEquals(listOf(listOf("tt1"), listOf("tt2")), awaitMatching { !it.isRefreshing }.ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `every catalog of every add-on gets a row, in manifest order`() = runBlocking {
        val a = addon("a", "top", "new")
        install(a)
        route("a", "tt1", catalog = "top")
        route("a", "tt2", catalog = "new")

        repository.homeRows().test {
            val done = awaitMatching { it.rows.size == 2 && !it.isRefreshing }
            assertEquals(listOf("top of a", "new of a"), done.rows.map { it.source.catalogName })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `catalogs that need an argument are not fetched`() = runBlocking {
        val a =
            harness.addon(
                "a",
                catalogs = listOf(catalogDefinition("top"), catalogDefinition("find", requiredExtra = "search")),
            )
        install(a)
        route("a", "tt1")

        repository.homeRows().test {
            awaitMatching { it.ids().isNotEmpty() && !it.isRefreshing }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf("/a/catalog/movie/top.json"), harness.requested)
    }

    @Test
    fun `a catalog with no titles shows no row`() = runBlocking {
        install(addon("a", "top"))
        route("a")

        repository.homeRows().test {
            val done = awaitMatching { !it.isRefreshing }
            assertEquals(emptyList<CatalogRow>(), done.rows)
            assertEquals(emptyList<CatalogFailure>(), done.failures)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a refreshed first page replaces the pages after it`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        cache(a, "old1", "old2", age = 1.hours)
        cache(a, "old3", age = 1.hours, skip = 2)
        route("a", "new1")

        repository.homeRows().test {
            assertEquals(listOf(listOf("new1")), awaitMatching { !it.isRefreshing }.ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `rows leave and follow the add-ons as they are removed and reordered`() = runBlocking {
        val a = addon("a", "top")
        val b = addon("b", "top")
        install(a, b)
        cache(a, "tt1", age = 1.minutes)
        cache(b, "tt2", age = 1.minutes)

        repository.homeRows().test {
            assertEquals(listOf(listOf("tt1"), listOf("tt2")), awaitItem().ids())

            addons.reorder(a.url, 1)
            assertEquals(
                listOf(listOf("tt2"), listOf("tt1")),
                awaitMatching { it.ids().first() == listOf("tt2") }.ids(),
            )

            addons.remove(b.url)
            assertEquals(listOf(listOf("tt1")), awaitMatching { it.rows.size == 1 }.ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an old page is not mistaken for a newer fetch by a clock that went back`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        harness.database.catalogs.replaceCatalog(
            key(a),
            Cached(page("old"), Instant.parse("2030-01-01T00:00:00Z"), CacheFreshness.Unspecified),
        )
        route("a", "new")

        repository.homeRows().test {
            assertEquals(listOf(listOf("new")), awaitMatching { !it.isRefreshing && it.ids().isNotEmpty() }.ids())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
