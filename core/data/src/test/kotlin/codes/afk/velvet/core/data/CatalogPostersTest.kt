package codes.afk.velvet.core.data

import app.cash.turbine.test
import codes.afk.velvet.core.model.key
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The posters Setup's wall takes from the cache, and the one page it may add to it. */
internal class CatalogPostersTest : CatalogTestBase() {
    private fun poster(id: String) = "https://img.example.net/$id.jpg"

    @Test
    fun `cached posters come in add-on and catalog order, each once, up to the limit, and nothing is asked`() =
        runBlocking {
            val a = addon("a", "top", "new")
            val b = addon("b", "top")
            install(a, b)
            cache(a, "tt1", "tt2")
            cache(a, "tt2", "tt3", catalogId = "new")
            cache(b, "tt4", "tt5")

            repository.cachedPosters(limit = 4).test {
                assertEquals(listOf("tt1", "tt2", "tt3", "tt4").map(::poster), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(0, harness.server.requestCount)
        }

    @Test
    fun `an old cache still gives posters, later pages are left out, and nothing is cached gives none`() = runBlocking {
        val a = addon("a", "top")
        install(a)
        repository.cachedPosters(limit = 15).test {
            assertTrue(awaitItem().isEmpty())
            cache(a, "tt1", age = 400.days)
            cache(a, "tt9", skip = 100)
            assertEquals(listOf(poster("tt1")), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, harness.server.requestCount)
    }

    @Test
    fun `adding an add-on with nothing cached caches its first catalog once, and the posters follow`() = runBlocking {
        val a = addon("a", "top", "new")
        install(a)
        harness.route(
            "/a/catalog/movie/top.json",
            """{"metas":[""" +
                listOf("tt1", "tt2").joinToString(",") {
                    """{"id":"$it","type":"movie","name":"Title $it","poster":"${poster(it)}"}"""
                } +
                "]}",
        )

        repository.cachedPosters(limit = 15).test {
            assertTrue(awaitItem().isEmpty())
            repository.cacheFirstPage(a.key)
            assertEquals(listOf("tt1", "tt2").map(::poster), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        repository.cacheFirstPage(a.key)
        assertEquals("one request, the one Home makes first", 1, harness.requestsTo("/a/catalog/movie/top"))
        repository.homeRows().test {
            assertEquals(listOf("tt1", "tt2"), awaitItem().ids().first())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("Home found it fresh and asked no one for it", 1, harness.requestsTo("/a/catalog/movie/top"))
    }

    @Test
    fun `a failing catalog, an offline device or an unknown add-on leaves the cache as it was, silently`() =
        runBlocking {
            val a = addon("a", "top")
            val b = addon("b", "top")
            install(a, b)
            harness.route("/a/catalog/movie/top.json", "nonsense", code = 500)

            repository.cacheFirstPage(a.key)
            network.online.value = false
            repository.cacheFirstPage(b.key)
            repository.cacheFirstPage(addon("c", "top").key)

            assertEquals(1, harness.requestsTo("/a/catalog"))
            assertEquals(0, harness.requestsTo("/b/catalog"))
            repository.cachedPosters(limit = 15).test {
                assertTrue(awaitItem().isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
        }
}
