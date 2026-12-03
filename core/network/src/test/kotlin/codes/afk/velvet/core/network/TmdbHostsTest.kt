package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import java.io.IOException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import java.time.Duration
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import okhttp3.HttpUrl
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

/** Which of TMDB's two addresses is asked: [documented] first, and [spare] only when the first cannot be reached. */
class TmdbHostsTest {
    @get:Rule val folder = TemporaryFolder()

    private val documented = MockWebServer()
    private val spare = MockWebServer()
    private lateinit var documentedUrl: HttpUrl
    private lateinit var http: OkHttpClient
    private lateinit var client: TmdbClient

    @Before
    fun setUp() {
        documented.start()
        spare.start()
        documentedUrl = documented.url("/")
        // As in the app, with a wait short enough for a test; nothing is kept, so every call goes out.
        http =
            tmdbHttpClient(
                    createHttpClient("9.9", RecordingLogger()),
                    folder.root,
                    TmdbHosts(documentedUrl, spare.url("/")),
                )
                .newBuilder()
                .cache(null)
                .connectTimeout(Duration.ofMillis(500))
                .readTimeout(Duration.ofMillis(500))
                .build()
        client = TmdbClient(HttpFetcher(http, Dispatchers.IO), {}, documentedUrl.resolve("/3").toString())
    }

    @After
    fun tearDown() {
        http.connectionPool.evictAll()
        documented.close()
        spare.close()
    }

    private fun answer(name: String): MockResponse =
        MockResponse.Builder().body("""{"id":1,"name":"$name"}""").setHeader("Cache-Control", "no-store").build()

    private fun failing(code: Int): MockResponse = MockResponse.Builder().code(code).body("{}").build()

    private val reset: MockResponse
        get() = MockResponse.Builder().onRequestStart(SocketEffect.CloseSocket()).build()

    private val silent: MockResponse
        get() = MockResponse.Builder().onResponseStart(SocketEffect.Stall).build()

    private fun person(): Outcome<TmdbPerson> = runBlocking { client.person(TOKEN, 1) }

    private fun name(): String = (person() as Outcome.Success).value.name

    @Test
    fun `the documented address is asked, and the other is left alone`() {
        documented.enqueue(answer("From the documented one"))

        assertEquals("From the documented one", name())
        assertEquals(0, spare.requestCount)
    }

    @Test
    fun `when the documented address refuses the connection, the other is asked, with the same question`() {
        documented.close()
        spare.enqueue(answer("From the spare one"))

        assertEquals("From the spare one", name())
        val request = spare.takeRequest()
        assertEquals(
            "/3/person/1?append_to_response=combined_credits",
            request.url.encodedPath + "?" + request.url.query,
        )
        assertEquals("Bearer $TOKEN", request.headers["Authorization"])
        assertFalse(TOKEN in request.url.toString())
    }

    @Test
    fun `when the documented address resets the connection, the other is asked`() {
        repeat(3) { documented.enqueue(reset) }
        spare.enqueue(answer("From the spare one"))

        assertEquals("From the spare one", name())
    }

    @Test
    fun `when the documented address does not answer in time, the other is asked`() {
        repeat(3) { documented.enqueue(silent) }
        spare.enqueue(answer("From the spare one"))

        assertEquals("From the spare one", name())
    }

    @Test
    fun `an HTTP answer is the answer, whatever it says`() {
        listOf(
                401 to DomainError.Unauthorized,
                403 to DomainError.Unauthorized,
                404 to DomainError.NotFound,
                429 to DomainError.Http(429),
                500 to DomainError.Http(500),
                503 to DomainError.Http(503),
            )
            .forEach { (code, error) ->
                documented.enqueue(failing(code))
                assertEquals("$code", Outcome.Failure(error), person())
            }
        assertEquals(0, spare.requestCount)
    }

    @Test
    fun `the address that answered is asked first from then on`() {
        documented.close()
        spare.enqueue(answer("First"))
        spare.enqueue(answer("Second"))

        assertEquals("First", name())
        val asked = spare.requestCount
        assertEquals("Second", name())
        assertEquals(asked + 1, spare.requestCount)
    }

    @Test
    fun `the remembered address gives way again when it cannot be reached`() {
        documented.close()
        spare.enqueue(answer("From the spare one"))
        assertEquals("From the spare one", name())

        spare.close()
        MockWebServer().use { again ->
            again.start(documentedUrl.port)
            again.enqueue(answer("Back on the documented one"))

            assertEquals("Back on the documented one", name())
        }
    }

    @Test
    fun `when neither can be reached it is a network failure`() {
        documented.close()
        spare.close()

        assertEquals(Outcome.Failure(DomainError.Network), person())
    }

    @Test
    fun `nothing answering is unreachable, and a certificate that is not valid is not`() {
        val unreachable =
            listOf(
                ConnectException("refused"),
                SocketException("Connection reset"),
                SocketTimeoutException("timeout"),
                UnknownHostException("not found"),
                SSLHandshakeException("Connection closed by peer"),
                SSLException("Read error", SocketException("Connection reset by peer")),
                IOException("unexpected end of stream"),
            )
        val answered =
            listOf(
                SSLHandshakeException("not trusted").apply { initCause(CertificateException("not trusted")) },
                SSLPeerUnverifiedException("another name"),
            )

        unreachable.forEach { assertTrue("$it", it.isUnreachable()) }
        answered.forEach { assertFalse("$it", it.isUnreachable()) }
    }
}
