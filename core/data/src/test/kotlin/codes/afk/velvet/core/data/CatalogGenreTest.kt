package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogExtra
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.key
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** "More Drama": the first page of a catalog that lists a genre. */
internal class CatalogGenreTest : CatalogTestBase() {
    private fun genreCatalog(
        id: String,
        options: List<String> = listOf("Action", "Drama"),
        type: ContentType = ContentType.Movie,
        required: Boolean = false,
        alsoRequires: String? = null,
    ) =
        CatalogDefinition(
            type = type,
            id = id,
            name = id,
            extras =
                listOfNotNull(
                    CatalogExtra("genre", isRequired = required, options = options),
                    CatalogExtra("skip", isRequired = false, options = emptyList()),
                    alsoRequires?.let { CatalogExtra(it, isRequired = true, options = emptyList()) },
                ),
        )

    @Test
    fun `asks the first catalog that offers the genre, with the genre as it spells it`() = runBlocking {
        val a = harness.addon("a", catalogs = listOf(genreCatalog("top", options = listOf("Comedy"))))
        val b = harness.addon("b", catalogs = listOf(genreCatalog("top"), genreCatalog("imdbRating")))
        install(a, b)
        route("b", "tt1", "tt2", extras = "/genre=Drama")

        val answer = repository.titlesInGenre(ContentType.Movie, "drama").value()

        assertEquals(listOf("tt1", "tt2"), answer.titles.map { it.id })
        assertEquals(CatalogKey(b.key, ContentType.Movie, "top"), answer.catalog)
        assertEquals("Drama", answer.genre)
        assertEquals(1, harness.requestsTo("/b/catalog/movie/top/genre=Drama.json"))
        assertEquals(0, harness.requestsTo("/a/"))
    }

    @Test
    fun `a free-text genre extra takes any genre, and a genre with spaces is encoded`() = runBlocking {
        install(harness.addon("a", catalogs = listOf(genreCatalog("top", options = emptyList()))))
        route("a", "tt3", extras = "/genre=Science%20Fiction")

        val titles = repository.titlesInGenre(ContentType.Movie, "Science Fiction").value().titles

        assertEquals(listOf("tt3"), titles.map { it.id })
    }

    @Test
    fun `catalogs of another type, or that need another extra, are passed over`() = runBlocking {
        val a =
            harness.addon(
                "a",
                catalogs =
                    listOf(
                        genreCatalog("series", type = ContentType.Series),
                        genreCatalog("year", alsoRequires = "year"),
                        genreCatalog("top", required = true),
                    ),
            )
        install(a)
        route("a", "tt4", catalog = "top", extras = "/genre=Drama")

        assertEquals(listOf("tt4"), repository.titlesInGenre(ContentType.Movie, "Drama").value().titles.map { it.id })
    }

    @Test
    fun `no catalog that offers the genre is not found, and nobody is asked`() = runBlocking {
        install(harness.addon("a", catalogs = listOf(genreCatalog("top", options = listOf("Comedy")))))

        assertEquals(DomainError.NotFound, repository.titlesInGenre(ContentType.Movie, "Drama").error())
        assertEquals(0, harness.requestsTo("/a/"))
    }

    @Test
    fun `an add-on that fails is a failure`() = runBlocking {
        install(harness.addon("a", catalogs = listOf(genreCatalog("top"))))
        harness.route("/a/catalog/movie/top/genre=Drama.json", "{}", code = 500)

        assertEquals(DomainError.Http(500), repository.titlesInGenre(ContentType.Movie, "Drama").error())
    }
}
