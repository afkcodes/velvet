package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogExtra
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.key
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Search's Browse: the genres of the first movie catalog that lists them, each with a picture, kept a day. */
internal class CatalogBrowseTest : CatalogTestBase() {
    private val cinemetaGenres =
        listOf(
            "Action",
            "Adventure",
            "Animation",
            "Comedy",
            "Crime",
            "Drama",
            "History",
            "Mystery",
            "Sci-Fi",
            "Thriller",
        )

    private fun catalog(
        id: String,
        options: List<String>,
        type: ContentType = ContentType.Movie,
        alsoRequires: String? = null,
    ) =
        CatalogDefinition(
            type = type,
            id = id,
            name = id,
            extras =
                listOfNotNull(
                    CatalogExtra("genre", isRequired = false, options = options),
                    alsoRequires?.let { CatalogExtra(it, isRequired = true, options = emptyList()) },
                ),
        )

    /** A genre's page whose first title has a backdrop. */
    private fun genrePage(addon: String, genre: String, id: String, backdrop: String? = "https://img/$id-bg.jpg") {
        val art = backdrop?.let { ""","background":"$it"""" }.orEmpty()
        harness.route(
            "/$addon/catalog/movie/top/genre=$genre.json",
            """{"metas":[{"id":"$id","type":"movie","name":"$id","poster":"https://img/$id.jpg"$art}]}""",
        )
    }

    @Test
    fun `eight genres of the first movie catalog that lists them, the mock's first, each with its first backdrop`() =
        runBlocking {
            val series = catalog("series", cinemetaGenres, type = ContentType.Series)
            val byYear = catalog("year", listOf("2024"), alsoRequires = "year")
            val a = harness.addon("a", catalogs = listOf(series, byYear, catalog("top", cinemetaGenres)))
            install(a)
            cinemetaGenres.forEach { genrePage("a", it, "tt-$it") }

            val browse = checkNotNull(repository.browse())

            assertEquals(CatalogKey(a.key, ContentType.Movie, "top"), browse.catalog)
            assertEquals(
                listOf("Action", "Sci-Fi", "Drama", "Comedy", "Crime", "Thriller", "History", "Mystery"),
                browse.genres.map { it.genre },
            )
            assertEquals("https://img/tt-Action-bg.jpg", browse.genres.first().art)
            assertEquals(0, harness.requestsTo("/a/catalog/movie/top/genre=Adventure"))
        }

    @Test
    fun `a catalog with other genres offers its own, in its own order, after the mock's it has`() {
        // Spelled as the catalog spells them, which is what its genre extra takes.
        assertEquals(
            listOf("drama", "Western", "Romance", "Noir"),
            browseGenres(listOf("Western", "drama", "Romance", "Noir")),
        )
        assertEquals(listOf("Action", "Sci-Fi", "Animation"), browseGenres(listOf("Animation", "Sci-Fi", "Action")))
        assertEquals(8, browseGenres((1..20).map { "Genre $it" }).size)
    }

    @Test
    fun `a title without a backdrop lends its poster, and a genre that did not answer has no picture`() = runBlocking {
        install(harness.addon("a", catalogs = listOf(catalog("top", listOf("Action", "Drama")))))
        genrePage("a", "Action", "tt1", backdrop = null)
        harness.route("/a/catalog/movie/top/genre=Drama.json", "nope", code = 500)

        val genres = checkNotNull(repository.browse()).genres

        assertEquals(listOf(BrowseGenre("Action", "https://img/tt1.jpg"), BrowseGenre("Drama", null)), genres)
    }

    @Test
    fun `a genre's page is kept a day, then asked again`() = runBlocking {
        install(harness.addon("a", catalogs = listOf(catalog("top", listOf("Action")))))
        genrePage("a", "Action", "tt1")

        repository.browse()
        harness.clock.advanceBy(23.hours)
        repository.browse()
        assertEquals(1, harness.requestsTo("/a/catalog/movie/top/genre=Action"))

        harness.clock.advanceBy(2.hours)
        genrePage("a", "Action", "tt2")
        assertEquals("https://img/tt2-bg.jpg", checkNotNull(repository.browse()).genres.single().art)
        assertEquals(2, harness.requestsTo("/a/catalog/movie/top/genre=Action"))
    }

    @Test
    fun `a page that cannot be asked again is used while it is under a week past its day`() = runBlocking {
        install(harness.addon("a", catalogs = listOf(catalog("top", listOf("Action")))))
        genrePage("a", "Action", "tt1")
        repository.browse()

        harness.clock.advanceBy(3.days)
        harness.route("/a/catalog/movie/top/genre=Action.json", "nope", code = 500)

        assertEquals("https://img/tt1-bg.jpg", checkNotNull(repository.browse()).genres.single().art)
    }

    @Test
    fun `offline the kept pages are used however old, and nobody is asked`() = runBlocking {
        install(harness.addon("a", catalogs = listOf(catalog("top", listOf("Action", "Drama")))))
        genrePage("a", "Action", "tt1")
        genrePage("a", "Drama", "tt2")
        repository.browse()
        harness.clock.advanceBy(30.days)
        network.online.value = false

        val genres = checkNotNull(repository.browse()).genres

        assertEquals(listOf("https://img/tt1-bg.jpg", "https://img/tt2-bg.jpg"), genres.map { it.art })
        assertEquals(2, harness.requestsTo("/a/catalog/movie/top/genre="))
    }

    @Test
    fun `the kept genre pages never show as a row on Home`() = runBlocking {
        val a = harness.addon("a", catalogs = listOf(catalog("top", listOf("Action"))))
        install(a)
        genrePage("a", "Action", "tt9")
        route("a", "tt1", "tt2")
        repository.browse()

        val rows = repository.homeRows().first { !it.isRefreshing }

        assertEquals(listOf(listOf("tt1", "tt2")), rows.ids())
    }

    @Test
    fun `a film that leads several genres pictures the first, and the next takes the title after it`() {
        fun title(id: String) = MetaPreview(id, ContentType.Movie, id, "$id.jpg", null, null, emptyList(), "$id-bg.jpg")

        val art =
            distinctArt(
                listOf(
                    listOf(title("tt1"), title("tt2")),
                    listOf(title("tt1"), title("tt2"), title("tt3")),
                    listOf(title("tt1")),
                    null,
                )
            )

        // The third genre has only titles already taken: it lends its first rather than nothing.
        assertEquals(listOf("tt1-bg.jpg", "tt2-bg.jpg", "tt1-bg.jpg", null), art)
    }

    @Test
    fun `no catalog that lists its genres, no Browse`() = runBlocking {
        install(harness.addon("a", catalogs = listOf(catalog("top", options = emptyList()))))

        assertNull(repository.browse())
    }
}
