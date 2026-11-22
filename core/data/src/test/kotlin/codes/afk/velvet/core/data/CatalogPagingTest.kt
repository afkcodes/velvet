package codes.afk.velvet.core.data

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.catalogDefinition
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Paging: loading more of a catalog. */
internal class CatalogPagingTest : CatalogTestBase() {
    @Test
    fun `loading more asks for the page after the cached ones and the row grows`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        cache(a, "tt1", "tt2", age = 1.minutes)
        route("a", "tt3", "tt4", "tt5", extras = "/skip=2")
        val source = CatalogSource(key(a), "a", "top of a")

        repository.homeRows().test {
            assertTrue(awaitItem().rows.single().canLoadMore)

            assertEquals(3, repository.loadMore(source).value())

            val grown = awaitMatching { it.rows.single().items.size == 5 }
            assertEquals(listOf("tt1", "tt2", "tt3", "tt4", "tt5"), grown.rows.single().items.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, harness.requestsTo("/a/catalog/movie/top/skip=2.json"))
    }

    @Test
    fun `an empty page means the catalog has no more`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        cache(a, "tt1", age = 1.minutes)
        route("a", extras = "/skip=1")

        repository.homeRows().test {
            awaitItem()
            assertEquals(0, repository.loadMore(CatalogSource(key(a), "a", "top of a")).value())

            assertFalse(awaitMatching { !it.rows.single().canLoadMore }.rows.single().canLoadMore)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a catalog that does not page can't load more and nobody is asked`() = runBlocking {
        val a = harness.addon("a", catalogs = listOf(catalogDefinition("top", pages = false)))
        install(a)
        cache(a, "tt1", age = 1.minutes)

        repository.homeRows().test {
            assertFalse(awaitItem().rows.single().canLoadMore)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repository.loadMore(CatalogSource(key(a), "a", "top of a")).value())
        assertEquals(0, harness.requestsTo("/a/catalog"))
    }

    @Test
    fun `loading more fails with the add-on's error and leaves the cache alone`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        cache(a, "tt1", age = 1.minutes)
        harness.route("/a/catalog/movie/top/skip=1.json", "{}", code = 500)

        assertEquals(DomainError.Http(500), repository.loadMore(CatalogSource(key(a), "a", "top of a")).error())
        assertEquals(1, harness.database.catalogs.itemCount(key(a)))
    }

    @Test
    fun `loading more for a catalog that is not installed is not found`() = runBlocking {
        val stranger = addon("stranger", "top")

        assertEquals(DomainError.NotFound, repository.loadMore(CatalogSource(key(stranger), "x", "y")).error())
    }
}
