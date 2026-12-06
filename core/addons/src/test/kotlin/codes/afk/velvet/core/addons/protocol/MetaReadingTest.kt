package codes.afk.velvet.core.addons.protocol

import codes.afk.velvet.core.addons.MetaJson
import codes.afk.velvet.core.addons.fixture
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.toSummary
import codes.afk.velvet.core.network.velvetJson
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A meta answer is kept as text with only what Velvet reads, and read in two depths: whole for a title's page, and
 * without its episodes for a card or a hero, which must say exactly what the whole read says.
 */
class MetaReadingTest {
    private val series = fixture("cinemeta-meta-series-tt0903747.json")
    private val movie = fixture("cinemeta-meta-movie-tt1160419.json")

    private fun answer(body: String): MetaJson = (metaAnswerOf(body) as Outcome.Success).value.value

    /** The answer's meta decoded whole, straight from the add-on's text: what reading the kept text must equal. */
    private fun decodedWhole(body: String) =
        velvetJson
            .decodeFromJsonElement(
                MetaDto.serializer(),
                checkNotNull(velvetJson.parseToJsonElement(body).jsonObject["meta"]),
            )
            .toDetail()

    @Test
    fun `the kept text reads as the whole answer reads`() {
        assertEquals(decodedWhole(series), answer(series).detail())
        assertEquals(decodedWhole(movie), answer(movie).detail())
    }

    @Test
    fun `a card's read of a series says what the whole read says, without the episodes`() {
        val summary = checkNotNull(answer(series).summary())

        assertEquals(checkNotNull(answer(series).detail()).toSummary(), summary)
        assertEquals("Breaking Bad", summary.name)
        assertEquals(ContentType.Series, summary.type)
        assertEquals("https://images.metahub.space/logo/medium/tt0903747/img", summary.logo)
        assertEquals(listOf("Crime", "Drama", "Thriller"), summary.genres)
        assertEquals(9.5, summary.imdbRating!!, 0.0)
        // Seasons 1 and 2; the special (season 0) is not a season.
        assertEquals(2, summary.seasonCount)
        assertNull(summary.video)
    }

    @Test
    fun `a movie's summary has no seasons`() {
        val summary = checkNotNull(answer(movie).summary())

        assertEquals(checkNotNull(answer(movie).detail()).toSummary(), summary)
        assertNull(summary.seasonCount)
    }

    @Test
    fun `the episode asked about is picked out, by its id or else by its season and number`() {
        val json = answer(series)
        val detail = checkNotNull(json.detail())

        val byId = checkNotNull(json.summary("tt0903747:1:2")?.video)
        assertEquals(detail.toSummary("tt0903747:1:2").video, byId)
        assertEquals("https://episodes.metahub.space/tt0903747/1/2/w780.jpg", byId.thumbnail)

        // An add-on that spells its ids otherwise still lists the episode at its place.
        assertEquals("tt0903747:2:1", json.summary("1396:2:1")?.video?.id)
        assertNull(json.summary("tt0903747:9:9")?.video)
    }

    @Test
    fun `a card never reads the episodes, so one the whole read rejects does not stop it`() {
        // An episode without its id can't be decoded, so the whole detail can't be read; the summary steps over it.
        val body =
            """{"meta":{"id":"tt1","type":"series","name":"Show","videos":[{"season":1,"episode":1},
              {"id":"tt1:2:1","season":2,"episode":1}]}}"""

        assertNull(answer(body).detail())
        val summary = checkNotNull(answer(body).summary())
        assertEquals("Show", summary.name)
        assertEquals(2, summary.seasonCount)
    }

    @Test
    fun `nothing but what Velvet reads is kept, so no add-on's link or stream is cached`() {
        val body =
            """{"meta":{"id":"tt1","type":"series","name":"Show","behaviorHints":{"configurable":true},
              "links":[{"name":"Ana","category":"Cast","url":"stremio:///discover/https%3A%2F%2Fsecret.example%2Fmanifest.json"}],
              "videos":[{"id":"tt1:1:1","season":1,"episode":1,"streams":[{"url":"https://secret.example/file.mkv"}]}],
              "genres":["Drama"],"cast":[{"name":"nested"}]},"cacheMaxAge":60}"""

        val kept = answer(body).text

        assertFalse(kept, "secret" in kept)
        assertFalse(kept, "behaviorHints" in kept)
        // A list that should hold names but holds objects is not kept either.
        assertFalse(kept, "nested" in kept)
        assertEquals(listOf("Ana"), answer(body).detail()?.cast)
        assertEquals("tt1:1:1", answer(body).detail()?.videos?.single()?.id)
    }

    @Test
    fun `text that only looks like the episodes or like structure is read as text`() {
        val body =
            """{"meta":{"description":"Say \"videos\":[ and }{ ] and a \\ back-slash","id":"tt1","type":"series",
              "name":"Tricky \"Name\"","videos" : [ {"id":"tt1:1:1","season":1,"overview":"a \"season\":7 }"} ] }}"""

        val summary = checkNotNull(answer(body).summary())

        assertEquals("Tricky \"Name\"", summary.name)
        assertEquals("Say \"videos\":[ and }{ ] and a \\ back-slash", summary.description)
        assertEquals(1, summary.seasonCount)
        assertEquals(checkNotNull(answer(body).detail()).toSummary(), summary)
    }

    @Test
    fun `an answer that is not an object, or whose meta is not one, cannot be read`() {
        assertTrue((metaAnswerOf("<html>") as Outcome.Failure).error is DomainError.Parse)
        assertTrue((metaAnswerOf("""{"meta":"tt1"}""") as Outcome.Failure).error is DomainError.Parse)
    }

    @Test
    fun `a summary that lacks what every title has is none`() {
        assertNull(MetaJson("""{"type":"movie"}""").summary())
        assertNull(MetaJson("not json").summary())
        assertNotNull(MetaJson("""{"id":"tt1","type":"movie","name":"N","videos":[]}""").summary())
    }

    @Test
    fun `the freshness the add-on sent is read beside the meta`() {
        val freshness =
            (metaAnswerOf("""{"cacheMaxAge":600,"meta":{"id":"x","type":"movie","name":"N"},"staleError":-1}""")
                    as Outcome.Success)
                .value
                .freshness

        assertEquals(600L, freshness.maxAge?.inWholeSeconds)
        assertNull(freshness.staleRevalidate)
        assertEquals(0L, freshness.staleError?.inWholeSeconds)
    }
}
