package codes.afk.velvet.core.addons.protocol

import codes.afk.velvet.core.addons.fixture
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.network.velvetJson
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaParsingTest {
    private fun catalog(name: String) =
        velvetJson.decodeFromString(CatalogResponseDto.serializer(), fixture(name)).toModel().value

    private fun meta(name: String) =
        checkNotNull(velvetJson.decodeFromString(MetaResponseDto.serializer(), fixture(name)).toModel()).value

    @Test
    fun `reads a recorded Cinemeta catalog page`() {
        val page = catalog("cinemeta-catalog-top.json")

        assertEquals(4, page.size)
        val first = page.first()
        assertEquals("tt33764258", first.id)
        assertEquals(ContentType.Movie, first.type)
        assertEquals("The Odyssey", first.name)
        assertEquals("https://images.metahub.space/poster/small/tt33764258/img", first.poster)
        assertEquals("2026", first.releaseInfo)
        assertEquals(8.4, first.imdbRating!!, 0.0)
        assertEquals(listOf("Action", "Adventure", "Drama"), first.genres)
    }

    @Test
    fun `a catalog's title carries its backdrop and its logo, for its card`() {
        val first = catalog("cinemeta-catalog-top.json").first()
        assertEquals("https://images.metahub.space/background/medium/tt33764258/img", first.background)
        assertEquals("https://images.metahub.space/logo/medium/tt33764258/img", first.logo)
    }

    @Test
    fun `an empty rating is no rating`() {
        assertNull(catalog("cinemeta-catalog-top.json").last().imdbRating)
    }

    @Test
    fun `reads a search result page`() {
        assertEquals(
            listOf("Dune", "Dune: Part Two", "Dune"),
            catalog("cinemeta-catalog-search-dune.json").map { it.name },
        )
    }

    @Test
    fun `reads the detail of a series with its episodes`() {
        val series = meta("cinemeta-meta-series-tt0903747.json")

        assertEquals("tt0903747", series.id)
        assertEquals(ContentType.Series, series.type)
        assertEquals("Breaking Bad", series.name)
        assertEquals("2008–2013", series.releaseInfo)
        assertEquals("49 min", series.runtime)
        assertEquals(Instant.parse("2008-01-20T00:00:00Z"), series.released)
        assertEquals(9.5, series.imdbRating!!, 0.0)
        assertEquals(listOf("Crime", "Drama", "Thriller"), series.genres)
        assertEquals(listOf("Bryan Cranston", "Aaron Paul", "Anna Gunn"), series.cast)
        assertEquals(emptyList<String>(), series.directors)
        assertEquals("https://images.metahub.space/logo/medium/tt0903747/img", series.logo)
        assertTrue(series.background!!.endsWith("/tt0903747/img"))
    }

    @Test
    fun `episodes carry the id the stream request needs`() {
        val series = meta("cinemeta-meta-series-tt0903747.json")

        assertEquals(
            listOf("tt0903747:0:1", "tt0903747:1:1", "tt0903747:1:2", "tt0903747:1:3", "tt0903747:2:1"),
            series.videos.map { it.id },
        )
        val pilot = series.videos.first { it.id == "tt0903747:1:1" }
        assertEquals("Pilot", pilot.title)
        assertEquals(1, pilot.season)
        assertEquals(1, pilot.episode)
        assertEquals(Instant.parse("2008-01-21T05:00:00Z"), pilot.released)
        assertEquals("https://episodes.metahub.space/tt0903747/1/1/w780.jpg", pilot.thumbnail)
        assertTrue(pilot.overview!!.startsWith("When an unassuming high school chemistry teacher"))
    }

    @Test
    fun `a movie has no videos`() {
        val movie = meta("cinemeta-meta-movie-tt1160419.json")

        assertEquals("Dune", movie.name)
        assertEquals(listOf("Denis Villeneuve"), movie.directors)
        assertEquals(emptyList<Any>(), movie.videos)
    }

    @Test
    fun `a response without a meta maps to nothing`() {
        assertNull(velvetJson.decodeFromString(MetaResponseDto.serializer(), """{"meta":null}""").toModel())
        assertNull(velvetJson.decodeFromString(MetaResponseDto.serializer(), "{}").toModel())
    }

    @Test
    fun `tolerates numeric ratings, missing optional fields and unparsable dates`() {
        val text =
            """{"meta":{"id":"x:1","type":"anime","name":"N","imdbRating":7.5,"released":"soon",
              "videos":[{"id":"x:1:1","name":"E1","number":1,"season":1},{"id":"x:1:2","title":"E2","episode":2}]}}"""

        val meta = checkNotNull(velvetJson.decodeFromString(MetaResponseDto.serializer(), text).toModel()).value

        assertEquals(ContentType("anime"), meta.type)
        assertEquals(7.5, meta.imdbRating!!, 0.0)
        assertNull(meta.released)
        assertEquals(listOf("E1", "E2"), meta.videos.map { it.title })
        assertEquals(listOf(1, 2), meta.videos.map { it.episode })
    }

    private fun parsed(fields: String) =
        checkNotNull(
                velvetJson
                    .decodeFromString(
                        MetaResponseDto.serializer(),
                        """{"meta":{"id":"x","type":"movie","name":"N",$fields}}""",
                    )
                    .toModel()
            )
            .value

    @Test
    fun `reads the writers and the trailer of a recorded Cinemeta movie`() {
        val movie = meta("cinemeta-meta-movie-tt1160419.json")

        assertEquals(listOf("Jon Spaihts", "Denis Villeneuve", "Eric Roth"), movie.writers)
        assertEquals("w0HgHet0sxg", movie.trailerYoutubeId)
    }

    @Test
    fun `the trailer is the first well-formed YouTube id, a trailer before a teaser`() {
        val listed =
            """"trailers":[{"source":"aaaaaaaaaaa","type":"Teaser"},{"source":"dQw4w9WgXcQ","type":"Trailer"}]"""

        assertEquals("dQw4w9WgXcQ", parsed(listed).trailerYoutubeId)
        assertEquals(
            "abcdefghijk",
            parsed(""""trailerStreams":[{"title":"T","ytId":"abcdefghijk"}]""").trailerYoutubeId,
        )
    }

    @Test
    fun `a trailer id that is not an id, or no trailer, is no trailer`() {
        assertNull(parsed(""""trailers":[{"source":"x<script>","type":"Trailer"}]""").trailerYoutubeId)
        assertNull(parsed(""""trailers":[{"source":"https://youtu.be/dQw4w9WgXcQ"}]""").trailerYoutubeId)
        assertNull(parsed(""""trailers":[]""").trailerYoutubeId)
    }

    @Test
    fun `people given only as links are read from the links`() {
        val links =
            """"links":[{"name":"Ana","category":"Cast","url":"stremio:///search?search=Ana"},
              {"name":"Bo","category":"Directors","url":"x"},{"name":"Cy","category":"Writers","url":"x"},
              {"name":"Drama","category":"Genres","url":"x"},{"name":" ","category":"Cast","url":"x"}]"""

        val meta = parsed(links)

        assertEquals(listOf("Ana"), meta.cast)
        assertEquals(listOf("Bo"), meta.directors)
        assertEquals(listOf("Cy"), meta.writers)
    }

    @Test
    fun `the lists of people win over the links`() {
        val meta = parsed(""""director":["Dee"],"links":[{"name":"Bo","category":"Directors"}]""")

        assertEquals(listOf("Dee"), meta.directors)
    }
}
