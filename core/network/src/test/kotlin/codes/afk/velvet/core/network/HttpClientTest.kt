package codes.afk.velvet.core.network

import java.util.concurrent.TimeUnit
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HttpClientTest {
    private val server = MockWebServer()

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `identifies itself as Velvet with the app version and nothing else`() {
        server.enqueue(MockResponse.Builder().body("{}").build())
        val client = createHttpClient(appVersion = "1.2.3", logger = RecordingLogger())

        client.newCall(Request.Builder().url(server.url("/x")).build()).execute().close()

        assertEquals("Velvet/1.2.3", server.takeRequest().headers["User-Agent"])
    }

    @Test
    fun `every call is bounded by a timeout`() {
        val client = createHttpClient(appVersion = "1.0.0", logger = RecordingLogger())

        assertTrue(client.connectTimeoutMillis in 1..TimeUnit.SECONDS.toMillis(10))
        assertTrue(client.readTimeoutMillis in 1..TimeUnit.SECONDS.toMillis(30))
        assertTrue(client.callTimeoutMillis in 1..TimeUnit.SECONDS.toMillis(60))
    }

    @Test
    fun `logs the host and status of a request but never its path or query`() {
        server.enqueue(MockResponse.Builder().body("{}").build())
        val logger = RecordingLogger()
        val client = createHttpClient(appVersion = "1.0.0", logger = logger)

        client
            .newCall(
                Request.Builder().url(server.url("/stremio/fake-uuid/ZmFrZQ/manifest.json?token=fake-token")).build()
            )
            .execute()
            .close()

        val line = logger.lines.single()
        assertTrue(line, line.contains("GET ${server.hostName} -> 200"))
        assertTrue(line, !line.contains("fake-uuid") && !line.contains("ZmFrZQ") && !line.contains("fake-token"))
    }

    @Test
    fun `logs tailnet instead of a tailscale host`() {
        val logger = RecordingLogger()
        val client =
            createHttpClient(appVersion = "1.0.0", logger = logger)
                .newBuilder()
                .dns { listOf(java.net.InetAddress.getLoopbackAddress()) }
                .build()
        server.enqueue(MockResponse.Builder().body("{}").build())

        client
            .newCall(Request.Builder().url("http://box.fake-tailnet.ts.net:${server.port}/x").build())
            .execute()
            .close()

        val line = logger.lines.single()
        assertTrue(line, line.contains("GET tailnet -> 200"))
        assertTrue(line, !line.contains("fake-tailnet"))
    }
}
