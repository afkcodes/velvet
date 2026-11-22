package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@Serializable private data class Reply(val name: String, val count: Int = 0)

class HttpFetcherTest {
    private val server = MockWebServer()
    private val logger = RecordingLogger()
    private val fetcher = HttpFetcher(createHttpClient("1.0.0", logger), Dispatchers.IO)

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun get(path: String = "/x", headers: Map<String, String> = emptyMap()): Outcome<Reply> = runBlocking {
        fetcher.getJson(server.url(path).toString(), Reply.serializer(), headers)
    }

    private fun reply(code: Int, body: String = "") = MockResponse.Builder().code(code).body(body).build()

    @Test
    fun `decodes a successful response`() {
        server.enqueue(reply(200, """{"name":"Dune","count":3}"""))

        assertEquals(Outcome.Success(Reply("Dune", 3)), get())
    }

    @Test
    fun `unknown keys and null values for defaulted fields are tolerated`() {
        server.enqueue(reply(200, """{"name":"Dune","count":null,"extra":{"deep":[1,2]}}"""))

        assertEquals(Outcome.Success(Reply("Dune", 0)), get())
    }

    @Test
    fun `sends the headers it is given`() {
        server.enqueue(reply(200, """{"name":"x"}"""))

        get(headers = mapOf("Authorization" to "Basic ZmFrZQ=="))

        assertEquals("Basic ZmFrZQ==", server.takeRequest().headers["Authorization"])
    }

    @Test
    fun `maps http statuses to domain errors`() {
        mapOf(
                401 to DomainError.Unauthorized,
                403 to DomainError.Unauthorized,
                404 to DomainError.NotFound,
                429 to DomainError.Http(429),
                500 to DomainError.Http(500),
            )
            .forEach { (status, error) ->
                server.enqueue(reply(status, """{"name":"ignored"}"""))
                assertEquals("status $status", Outcome.Failure(error), get())
            }
    }

    @Test
    fun `malformed json is a parse error that does not echo the body`() {
        server.enqueue(reply(200, """{"name": "https://cdn.example.org/fake-secret-token" oops"""))

        val outcome = get()

        val error = (outcome as Outcome.Failure).error as DomainError.Parse
        assertFalse(error.detail, error.detail.contains("fake-secret-token"))
    }

    @Test
    fun `json of the wrong shape is a parse error`() {
        server.enqueue(reply(200, """{"count":"not a number"}"""))

        assertTrue(((get() as Outcome.Failure).error) is DomainError.Parse)
    }

    @Test
    fun `an empty body is a parse error`() {
        server.enqueue(reply(200, ""))

        assertTrue((get() as Outcome.Failure).error is DomainError.Parse)
    }

    @Test
    fun `a refused connection is a network error`() {
        val url = server.url("/x").toString()
        server.close()

        val outcome = runBlocking { fetcher.getJson(url, Reply.serializer()) }

        assertEquals(Outcome.Failure(DomainError.Network), outcome)
    }

    @Test
    fun `a transport timeout is a timeout error`() {
        val client = OkHttpClient.Builder().addInterceptor { throw SocketTimeoutException("timeout") }.build()

        val outcome = runBlocking {
            HttpFetcher(client, Dispatchers.IO).getJson(server.url("/x").toString(), Reply.serializer())
        }

        assertEquals(Outcome.Failure(DomainError.Timeout), outcome)
    }

    @Test
    fun `an io failure is a network error`() {
        val client = OkHttpClient.Builder().addInterceptor { throw IOException("reset") }.build()

        val outcome = runBlocking {
            HttpFetcher(client, Dispatchers.IO).getJson(server.url("/x").toString(), Reply.serializer())
        }

        assertEquals(Outcome.Failure(DomainError.Network), outcome)
    }

    @Test
    fun `a url that is not http is a failure, not a crash`() {
        val outcome = runBlocking { fetcher.getJson("not a url", Reply.serializer()) }

        assertTrue((outcome as Outcome.Failure).error is DomainError.Parse)
    }

    @Test
    fun `cancelling the caller cancels the request instead of reporting a failure`() = runBlocking {
        server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())
        val call = async(Dispatchers.IO) { fetcher.getJson(server.url("/x").toString(), Reply.serializer()) }
        server.takeRequest()

        call.cancelAndJoin()

        assertTrue(call.isCancelled)
    }

    @Test
    fun `failed requests are logged without their path or query`() {
        server.enqueue(reply(500))

        get("/stremio/fake-uuid/ZmFrZQ/stream.json?token=fake-token")

        val joined = logger.lines.joinToString("\n")
        assertTrue(joined, joined.contains("-> 500"))
        assertFalse(joined, joined.contains("fake-uuid") || joined.contains("fake-token"))
    }
}
