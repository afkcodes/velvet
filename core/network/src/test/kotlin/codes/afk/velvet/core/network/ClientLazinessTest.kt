package codes.afk.velvet.core.network

import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@Serializable private data class Ok(val ok: Boolean)

/**
 * Building the HTTP client loads the TLS stack (tens of milliseconds on a phone), so it must not happen on the thread
 * that injects it, which is the main thread: the client is built when the first request needs it, on the IO dispatcher.
 */
class ClientLazinessTest {
    private val builds = AtomicInteger()
    private val builtOn = AtomicReference<String>()
    private val io = Executors.newSingleThreadExecutor { Thread(it, "io-under-test") }.asCoroutineDispatcher()

    /** Like Dagger's own `Lazy`: built by the first `get()`, the same client after it. */
    private val lazyClient =
        object : dagger.Lazy<OkHttpClient> {
            private val client by lazy {
                builds.incrementAndGet()
                builtOn.set(Thread.currentThread().name)
                createHttpClient("1.0.0", RecordingLogger())
            }

            override fun get(): OkHttpClient = client
        }

    @Test
    fun `providing the fetcher builds no client`() {
        NetworkModule.httpFetcher(lazyClient, io)

        assertEquals(0, builds.get())
    }

    @Test
    fun `the first request builds the client on the IO dispatcher, once`() {
        val server = MockWebServer()
        server.start()
        try {
            repeat(2) { server.enqueue(MockResponse.Builder().body("""{"ok":true}""").build()) }
            val fetcher = NetworkModule.httpFetcher(lazyClient, io)
            val mainThread = Thread.currentThread().name

            runBlocking {
                fetcher.getJson(server.url("/x").toString(), Ok.serializer())
                fetcher.getJson(server.url("/x").toString(), Ok.serializer())
            }

            assertEquals(1, builds.get())
            assertTrue(builtOn.get().startsWith("io-under-test"))
            assertNotEquals(mainThread, builtOn.get())
        } finally {
            server.close()
        }
    }
}
