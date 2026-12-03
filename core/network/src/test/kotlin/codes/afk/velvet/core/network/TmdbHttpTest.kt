package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val TOKEN = "made.up.token"
private const val PERSON = """{"id":1,"name":"First Actor"}"""

/** What is kept of TMDB's answers, for how long, and what never is. */
class TmdbHttpTest {
    @get:Rule val folder = TemporaryFolder()

    private val server = MockWebServer()
    private val logger = RecordingLogger()
    private val http: OkHttpClient by lazy {
        val hosts = TmdbHosts(server.url("/"), server.url("/"))
        tmdbHttpClient(createHttpClient("9.9", logger), folder.root, hosts)
    }
    private val client by lazy {
        TmdbClient(
            HttpFetcher(http, Dispatchers.IO),
            { http.cache?.evictAll() },
            server.url("/3").toString(),
        )
    }

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        http.cache?.close()
        server.close()
    }

    /** An answer TMDB sent [age] ago, saying itself that it may be kept for a minute and varies by the token. */
    private fun answered(age: Duration, code: Int = 200): MockResponse {
        val sent = DateTimeFormatter.RFC_1123_DATE_TIME.format(Instant.now().minus(age).atOffset(ZoneOffset.UTC))
        val answer =
            MockResponse.Builder()
                .code(code)
                .setHeader("Date", sent)
                .setHeader("Cache-Control", "public, max-age=60")
                .setHeader("Vary", "Authorization, Accept-Encoding")
                .setHeader("ETag", "\"one\"")
        return (if (code == 200) answer.body(PERSON) else answer).build()
    }

    private fun person(): Outcome<TmdbPerson> = runBlocking { client.person(TOKEN, 1) }

    /** Everything in the folder; the answers are plain text, for the test server does not zip them. */
    private fun onDisk(): String =
        folder.root.walk().filter(File::isFile).joinToString("\n") { it.readBytes().decodeToString() }

    @Test
    fun `an answer is kept for seven days`() {
        server.enqueue(answered(Duration.ofDays(6)))

        val first = person()
        val second = person()

        assertEquals("First Actor", (first as Outcome.Success).value.name)
        assertEquals(first, second)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `an answer older than seven days is asked for again`() {
        server.enqueue(answered(Duration.ofDays(8)))
        server.enqueue(answered(Duration.ZERO))

        person()
        person()

        assertEquals(2, server.requestCount)
    }

    @Test
    fun `an answer TMDB says has not changed is kept for another seven days`() {
        server.enqueue(answered(Duration.ofDays(8)))
        server.enqueue(answered(Duration.ofDays(3), code = 304))

        person()
        val again = person()
        person()

        assertEquals("First Actor", (again as Outcome.Success).value.name)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `the token is never written to the device, whatever TMDB says the answer varies by`() {
        server.enqueue(answered(Duration.ofDays(8)))
        server.enqueue(answered(Duration.ofDays(3), code = 304))

        person()
        person()
        http.cache?.flush()

        assertTrue("First Actor" in onDisk())
        assertFalse(TOKEN in onDisk())
        assertFalse("Authorization" in onDisk())
    }

    @Test
    fun `checking a token always asks TMDB`() {
        server.enqueue(MockResponse.Builder().body("""{"success":true}""").build())
        server.enqueue(MockResponse.Builder().code(401).body("{}").build())

        assertEquals(Outcome.Success(Unit), runBlocking { client.check(TOKEN) })
        assertEquals(Outcome.Failure(DomainError.Unauthorized), runBlocking { client.check("another.made.up") })
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `a failure is not kept`() {
        server.enqueue(MockResponse.Builder().code(503).build())
        server.enqueue(answered(Duration.ZERO))

        assertEquals(Outcome.Failure(DomainError.Http(503)), person())
        assertTrue(person() is Outcome.Success)
    }

    @Test
    fun `forgetting leaves nothing to answer from`() {
        server.enqueue(answered(Duration.ZERO))
        server.enqueue(answered(Duration.ZERO))

        person()
        runBlocking { client.forget() }
        person()

        assertEquals(2, server.requestCount)
    }

    @Test
    fun `what is kept is bounded`() {
        assertEquals(TMDB_CACHE_BYTES, http.cache?.maxSize())
    }

    @Test
    fun `the log names TMDB's host and nothing of the token, and the request says Velvet`() {
        server.enqueue(answered(Duration.ZERO))

        person()

        assertEquals("Velvet", server.takeRequest().headers["User-Agent"])
        assertTrue(logger.lines.isNotEmpty())
        assertTrue(logger.lines.none { TOKEN in it || "person" in it })
    }

    @Test
    fun `a redirect is not followed, so the token goes nowhere else`() {
        server.enqueue(MockResponse.Builder().code(302).setHeader("Location", "/elsewhere").build())

        assertTrue(person() is Outcome.Failure)
        assertEquals(1, server.requestCount)
    }
}
