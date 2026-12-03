package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val TOKEN = "made.up.token"

/** The parser, on answers of TMDB's shape with made-up people and titles. */
class TmdbClientTest {
    private val server = MockWebServer()
    private val client by lazy {
        TmdbClient(HttpFetcher(OkHttpClient(), Dispatchers.IO), {}, server.url("/3").toString())
    }

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private fun <T> ask(call: suspend TmdbClient.() -> Outcome<T>): Outcome<T> = runBlocking { client.call() }

    private fun <T> Outcome<T>.value(): T = (this as Outcome.Success).value

    private fun path(): String =
        server.takeRequest().url.let { it.encodedPath + it.query?.let { q -> "?$q" }.orEmpty() }

    @Test
    fun `a title is found by its IMDb id, a movie apart from a series of the same id`() {
        answer("""{"movie_results":[{"id":11,"title":"A Film"}],"tv_results":[{"id":22,"name":"A Show"}]}""")
        answer("""{"movie_results":[{"id":11}],"tv_results":[{"id":22}]}""")

        assertEquals(11, ask { find(TOKEN, TmdbKind.Movie, "tt0000001") }.value())
        assertEquals(22, ask { find(TOKEN, TmdbKind.Series, "tt0000001") }.value())
        assertEquals("/3/find/tt0000001?external_source=imdb_id", path())
    }

    @Test
    fun `a title TMDB does not know is not found`() {
        answer("""{"movie_results":[],"tv_results":[{"id":22}]}""")

        assertEquals(Outcome.Failure(DomainError.NotFound), ask { find(TOKEN, TmdbKind.Movie, "tt0000001") })
    }

    @Test
    fun `an id that is not a title's IMDb id is not asked about`() {
        listOf("kitsu:1", "tt", "nm0000001", "tt1/../../x").forEach {
            assertEquals(Outcome.Failure(DomainError.NotFound), ask { find(TOKEN, TmdbKind.Series, it) })
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `a film's cast comes as billed, with what is missing left out`() {
        answer(
            """{"id":11,"cast":[
                {"id":3,"name":"Third Actor","character":"","profile_path":null,"order":2},
                {"id":1,"name":" First Actor ","character":"The Lead","profile_path":"/one.jpg","order":0},
                {"id":2,"name":"Second Actor","character":null,"order":1},
                {"id":4,"name":"","character":"Nobody","order":3}],
               "crew":[{"id":9,"name":"A Director"}]}"""
        )

        assertEquals(
            listOf(
                TmdbCredit(1, "First Actor", "The Lead", "https://image.tmdb.org/t/p/w185/one.jpg"),
                TmdbCredit(2, "Second Actor", null, null),
                TmdbCredit(3, "Third Actor", null, null),
            ),
            ask { cast(TOKEN, TmdbKind.Movie, 11) }.value(),
        )
        assertEquals("/3/movie/11/credits", path())
    }

    @Test
    fun `in a whole series each person plays the part they had longest`() {
        answer(
            """{"cast":[{"id":1,"name":"First Actor","order":0,"profile_path":"/one.jpg","total_episode_count":12,
               "roles":[{"character":"A Guest","episode_count":2},{"character":"The Lead","episode_count":10}]},
               {"id":2,"name":"Second Actor","order":1,"roles":[]}]}"""
        )

        val cast = ask { cast(TOKEN, TmdbKind.Series, 22) }.value()

        assertEquals(listOf("The Lead", null), cast.map { it.character })
        assertEquals("/3/tv/22/aggregate_credits", path())
    }

    @Test
    fun `an episode's regulars come before its guests, and nobody twice`() {
        answer(
            """{"cast":[{"id":1,"name":"First Actor","character":"The Lead","order":0}],
               "guest_stars":[{"id":7,"name":"Later Guest","character":"Cook","order":901},
                 {"id":6,"name":"First Guest","character":"Baker","order":900},
                 {"id":1,"name":"First Actor","character":"The Twin","order":902}],
               "crew":[]}"""
        )

        val cast = ask { episodeCast(TOKEN, 22, 1, 3) }.value()

        assertEquals(listOf("First Actor", "First Guest", "Later Guest"), cast.map { it.name })
        assertEquals("/3/tv/22/season/1/episode/3/credits", path())
    }

    @Test
    fun `at most thirty of a cast are read`() {
        val people = (1..40).joinToString(",") { """{"id":$it,"name":"Actor $it","order":$it}""" }
        answer("""{"cast":[$people]}""")

        val cast = ask { cast(TOKEN, TmdbKind.Movie, 11) }.value()

        assertEquals((1..30).toList(), cast.map { it.personId })
    }

    @Test
    fun `a person comes with their films and shows, most popular first and each once`() {
        answer(
            """{"id":1,"name":"First Actor","biography":" Born somewhere. ","profile_path":"/one.jpg",
               "combined_credits":{"cast":[
                 {"id":5,"media_type":"movie","title":"Small Film","release_date":"1999-05-01","popularity":1.5},
                 {"id":6,"media_type":"tv","name":"Big Show","first_air_date":"2020-01-01","poster_path":"/six.jpg","popularity":90.0},
                 {"id":6,"media_type":"tv","name":"Big Show","character":"Another part","popularity":90.0},
                 {"id":6,"media_type":"movie","title":"Same Number","release_date":"","popularity":10.0},
                 {"id":8,"media_type":"person","name":"Not a title","popularity":99.0},
                 {"id":9,"media_type":"movie","title":"Adults Only","popularity":99.0,"adult":true}]}}"""
        )

        val person = ask { person(TOKEN, 1) }.value()

        assertEquals("First Actor" to "Born somewhere.", person.name to person.biography)
        assertEquals("https://image.tmdb.org/t/p/h632/one.jpg", person.photo)
        assertEquals(
            listOf(
                TmdbTitle(6, TmdbKind.Series, "Big Show", 2020, "https://image.tmdb.org/t/p/w342/six.jpg"),
                TmdbTitle(6, TmdbKind.Movie, "Same Number", null, null),
                TmdbTitle(5, TmdbKind.Movie, "Small Film", 1999, null),
            ),
            person.titles,
        )
        assertEquals("/3/person/1?append_to_response=combined_credits", path())
    }

    @Test
    fun `talk shows, the news and appearing as themself do not crowd out the films`() {
        answer(
            """{"id":1,"name":"First Actor","combined_credits":{"cast":[
                 {"id":1,"media_type":"tv","name":"Talk Show","popularity":99.0,"genre_ids":[10767],"character":"Host"},
                 {"id":2,"media_type":"tv","name":"The News","popularity":98.0,"genre_ids":[10763]},
                 {"id":3,"media_type":"tv","name":"The Awards","popularity":97.0,"character":"Self - Presenter"},
                 {"id":4,"media_type":"movie","title":"A Film","popularity":1.0,"character":"My Other Self"}]}}"""
        )

        assertEquals(listOf("A Film"), ask { person(TOKEN, 1) }.value().titles.map { it.name })
    }

    @Test
    fun `someone who only appears as themself keeps those titles`() {
        answer(
            """{"id":1,"name":"A Presenter","biography":"","combined_credits":{"cast":[
                 {"id":3,"media_type":"tv","name":"Nature","popularity":97.0,"character":"Self - Narrator"}]}}"""
        )

        val person = ask { person(TOKEN, 1) }.value()

        assertEquals(listOf("Nature"), person.titles.map { it.name })
        assertNull(person.biography)
    }

    @Test
    fun `a title's IMDb id is read, and one without it is not found`() {
        answer("""{"id":11,"imdb_id":"tt0000001","facebook_id":null}""")
        answer("""{"id":22,"imdb_id":null}""")
        answer("""{"id":23,"imdb_id":""}""")

        assertEquals("tt0000001", ask { imdbId(TOKEN, TmdbKind.Movie, 11) }.value())
        assertEquals(Outcome.Failure(DomainError.NotFound), ask { imdbId(TOKEN, TmdbKind.Series, 22) })
        assertEquals(Outcome.Failure(DomainError.NotFound), ask { imdbId(TOKEN, TmdbKind.Series, 23) })
        assertEquals("/3/movie/11/external_ids", path())
        assertEquals("/3/tv/22/external_ids", path())
    }

    @Test
    fun `the token goes in a header and never in the address`() {
        answer("""{"success":true}""")

        assertEquals(Outcome.Success(Unit), ask { check(TOKEN) })
        val request = server.takeRequest()

        assertEquals("Bearer $TOKEN", request.headers["Authorization"])
        assertEquals("/3/authentication", request.url.encodedPath)
        assertFalse(TOKEN in request.url.toString())
        assertNull(request.headers["Cookie"])
    }

    @Test
    fun `a token TMDB does not take is unauthorized`() {
        answer("""{"status_code":7,"success":false}""", code = 401)

        assertEquals(Outcome.Failure(DomainError.Unauthorized), ask { check(TOKEN) })
    }

    @Test
    fun `an answer that is not json is a parse failure`() {
        answer("<html>")

        assertTrue((ask { person(TOKEN, 1) } as Outcome.Failure).error is DomainError.Parse)
    }
}
