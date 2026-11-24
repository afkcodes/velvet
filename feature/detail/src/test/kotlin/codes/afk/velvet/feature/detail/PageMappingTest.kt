package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.data.GenreTitles
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.testing.metaPreview
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The top of the page, its story and people, and "More Drama". */
class PageMappingTest {
    @Test
    fun `a movie's top says its kind, rating, year, runtime and first genre`() {
        val title = titleUiOf(movie(), logoIsDark = true)

        assertEquals("Movie", title.kicker)
        assertEquals("Dune: Part Two", title.name)
        assertEquals("8.4", title.rating)
        assertEquals(listOf("2024", "2 h 47 min", "Adventure"), title.facts)
        assertEquals("https://img.example.net/tt1-bg.jpg", title.art)
        assertEquals(true, title.logoIsDark)
    }

    @Test
    fun `a series' top says its seasons, not counting the specials, and the year it began`() {
        val title = titleUiOf(series(extra = listOf(episode("tt5", 0, 1))), logoIsDark = null)

        assertEquals("Series", title.kicker)
        assertEquals(listOf("2022", "2 seasons", "Drama"), title.facts)
        assertEquals(listOf("2022", "1 season", "Drama"), titleUiOf(series(seasons = 1), null).facts)
    }

    @Test
    fun `what the add-on left out is left out`() {
        val bare =
            movie()
                .copy(
                    releaseInfo = null,
                    released = Instant.parse("2019-05-01T00:00:00Z"),
                    runtime = " ",
                    imdbRating = 0.0,
                    genres = emptyList(),
                    background = null,
                    logo = null,
                )

        val title = titleUiOf(bare, logoIsDark = null)

        assertEquals(listOf("2019"), title.facts)
        assertNull(title.rating)
        assertEquals(bare.poster, title.art)
        assertEquals(false, title.logoIsDark)
    }

    @Test
    fun `another kind of title is called by its own type`() {
        assertEquals("Anime", kickerOf(ContentType("anime")))
    }

    @Test
    fun `a movie's facts name its director, three stars and its writers`() {
        val about = aboutOf(movie())

        assertEquals("Paul Atreides unites with the Fremen.", about.overview)
        assertEquals(
            listOf(
                FactUi("Director", "Denis Villeneuve"),
                FactUi("Starring", "Timothée Chalamet, Zendaya, Rebecca Ferguson"),
                FactUi("Writers", "Denis Villeneuve, Jon Spaihts"),
            ),
            about.facts,
        )
    }

    @Test
    fun `a series' facts name its stars and its genres`() {
        assertEquals(
            listOf(
                FactUi("Starring", "Adam Scott, Britt Lower, Zach Cherry"),
                FactUi("Genres", "Drama, Mystery, Sci-Fi"),
            ),
            aboutOf(series()).facts,
        )
    }

    @Test
    fun `one person is a director, two are directors, and nobody is no line`() {
        val two =
            movie()
                .copy(
                    directors = listOf("Joel Coen", "Ethan Coen", " "),
                    writers = listOf("Joel Coen"),
                    cast = emptyList(),
                )

        assertEquals(
            listOf(FactUi("Directors", "Joel Coen, Ethan Coen"), FactUi("Writer", "Joel Coen")),
            aboutOf(two).facts,
        )
        assertEquals(
            emptyList<FactUi>(),
            aboutOf(movie().copy(directors = emptyList(), cast = emptyList(), writers = emptyList())).facts,
        )
        assertNull(aboutOf(movie().copy(description = "  ")).overview)
    }

    @Test
    fun `more of the first genre is for movies only`() {
        assertEquals("Adventure", moreGenreOf(movie()))
        assertNull(moreGenreOf(series()))
        assertNull(moreGenreOf(movie().copy(genres = emptyList())))
    }

    @Test
    fun `more leaves out the title itself and says its genre`() {
        val more =
            checkNotNull(moreOf("Drama", found(metaPreview("tt9"), metaPreview("tt1"), metaPreview("tt9")), id = "tt1"))

        assertEquals("More Drama", more.heading)
        assertEquals(listOf("tt9"), more.titles.map { it.id })
        assertEquals(SeeAllTarget(catalog, "drama"), more.seeAll)
        assertNull(moreOf("Drama", found(metaPreview("tt1")), id = "tt1"))
        assertNull(moreOf("Drama", null, id = "tt1"))
    }

    @Test
    fun `more shows at most twenty titles`() {
        val many = (2..40).map { metaPreview("tt$it") }

        assertEquals(20, checkNotNull(moreOf("Drama", found(*many.toTypedArray()), id = "tt1")).titles.size)
    }

    @Test
    fun `the sources name the movie, and an episode by its season, number and title`() {
        assertEquals("S2 · E3 · Episode title 2.3", subjectOf(series(), "tt5:2:3"))
        assertEquals("Dune: Part Two", subjectOf(movie(), "tt1"))
        assertEquals("Severance", subjectOf(series(), null))
    }

    @Test
    fun `a special says Special and its number, and an episode without a title only its place`() {
        val special = Video("tt5:0:1", "Cold Open", 0, 1, null, null, null)
        val untitled = Video("tt5:3:1", "tt5:3:1", 3, 1, null, null, null)
        val detail = series(extra = listOf(special, untitled))
        assertEquals("Special 1 · Cold Open", subjectOf(detail, "tt5:0:1"))
        assertEquals("S3 · E1", subjectOf(detail, "tt5:3:1"))
    }

    private val catalog = CatalogKey(AddonKey("cinemeta"), ContentType.Movie, "top")

    private fun found(vararg titles: MetaPreview) = GenreTitles(catalog, "drama", titles.toList())
}
