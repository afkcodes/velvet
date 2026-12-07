package codes.afk.velvet.core.data

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.catalogDefinition
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Offline: Home serves what is remembered. See all: a catalog's genres and its pages. */
internal class CatalogOfflineTest : CatalogTestBase() {
    @Test
    fun `offline the remembered rows are shown however old, nothing is asked, and the rows say offline`() =
        runBlocking {
            val a = addon("a", "top")
            install(a)
            cache(a, "tt1", "tt2", age = 400.days)
            network.online.value = false

            repository.homeRows().test {
                val rows = awaitItem()
                assertTrue(rows.isOffline)
                assertEquals(listOf(listOf("tt1", "tt2")), rows.ids())
                assertFalse(rows.isRefreshing)
                assertTrue(rows.failures.isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(0, harness.requestsTo("/a/catalog"))
        }

    @Test
    fun `offline with nothing remembered there are no rows, and it is not refreshing`() = runBlocking {
        install(addon("a", "top"))
        network.online.value = false

        repository.homeRows().test {
            val rows = awaitItem()
            assertTrue(rows.isOffline)
            assertTrue(rows.rows.isEmpty())
            assertFalse(rows.isRefreshing)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `online an old cache is not shown as is`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        cache(a, "tt1", age = 400.days)
        route("a", "tt9", delay = 300)

        repository.homeRows().test {
            val first = awaitItem()
            assertFalse(first.isOffline)
            assertTrue("its old titles are not shown: the row waits for new ones", first.rows.single().isWaiting)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `coming back online asks the add-ons again`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        cache(a, "tt1", age = 400.days)
        route("a", "tt9")
        network.online.value = false

        repository.homeRows().test {
            assertTrue(awaitItem().isOffline)

            network.online.value = true

            val fresh = awaitMatching { !it.isOffline && !it.isRefreshing && it.ids() == listOf(listOf("tt9")) }
            assertFalse(fresh.isOffline)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a catalog says its genres, whether one is required, and whether it pages`() = runBlocking {
        val a =
            harness.addon(
                "a",
                catalogs =
                    listOf(
                        catalogDefinition("top", genres = listOf("Action", "Drama")),
                        catalogDefinition("year", genres = listOf("Comedy"), genreRequired = true, pages = false),
                        catalogDefinition("plain"),
                    ),
            )
        install(a)

        val top = repository.info(key(a, "top"))
        val year = repository.info(key(a, "year"))
        val plain = repository.info(key(a, "plain"))

        assertEquals(listOf("Action", "Drama"), top?.genres)
        assertFalse(top!!.genreRequired)
        assertTrue(top.canPage)
        assertTrue(year!!.genreRequired)
        assertFalse(year.canPage)
        assertEquals(emptyList<String>(), plain?.genres)
        assertEquals(CatalogSource(key(a, "top"), "a", "Popular"), top.source)
    }

    @Test
    fun `an unknown catalog or one of a switched-off add-on has no info`() = runBlocking {
        val a = addon("a", "top")
        install(a.copy(isEnabled = false))

        assertNull(repository.info(key(a)))
        assertNull(repository.info(key(a).copy(catalogId = "nope")))
    }

    @Test
    fun `a page is asked for with the genre and how many titles come before it`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        route("a", "tt3", "tt4", extras = "/genre=Action&skip=40")
        route("a", "tt1", extras = "/genre=Sci-Fi")
        route("a", "tt7")

        assertEquals(listOf("tt3", "tt4"), repository.page(key(a), "Action", 40).value().map { it.id })
        assertEquals(listOf("tt1"), repository.page(key(a), "Sci-Fi", 0).value().map { it.id })
        assertEquals(listOf("tt7"), repository.page(key(a), null, 0).value().map { it.id })
    }

    @Test
    fun `a page past the end is empty, and a page that fails says why`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        route("a", extras = "/skip=100")

        assertEquals(emptyList<Any>(), repository.page(key(a), null, 100).value())
        assertEquals(
            DomainError.NotFound,
            repository.page(key(a, "nope").copy(type = ContentType.Series), null, 0).error(),
        )
    }
}
