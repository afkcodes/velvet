package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.addons.AddonTimeouts
import codes.afk.velvet.core.network.HttpFetcher
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineDispatcher
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

/**
 * HTTP with no clock and no thread of its own, for tests of what happens over time: OkHttp's calls run on the caller's
 * thread and are answered from [routes] (a test may add one later) on the spot, so the only time a test sees is its
 * test scheduler's. A path with no route answers 404. Pass the test's own dispatcher as [ioDispatcher] and a request is
 * done as soon as the scheduler runs the coroutine that made it.
 */
internal class VirtualHttp(
    ioDispatcher: CoroutineDispatcher,
    val routes: MutableMap<String, String>,
    timeouts: AddonTimeouts = AddonTimeouts(),
) {
    private val paths = CopyOnWriteArrayList<String>()

    val client: AddonClient

    init {
        val http =
            OkHttpClient.Builder()
                .dispatcher(Dispatcher(InlineExecutor()))
                .addInterceptor(Interceptor { chain -> answer(chain) })
                .build()
        client = AddonClient(HttpFetcher(http, ioDispatcher), timeouts)
    }

    /** How many requests went to a path that starts with [pathPrefix]. */
    fun requestsTo(pathPrefix: String): Int = paths.count { it.startsWith(pathPrefix) }

    private fun answer(chain: Interceptor.Chain): Response {
        val url = chain.request().url
        val target = url.encodedPath + (url.encodedQuery?.let { "?$it" } ?: "")
        paths += target
        val body = routes[target]
        return Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(if (body == null) 404 else 200)
            .message(if (body == null) "Not Found" else "OK")
            .body((body ?: "{}").toResponseBody())
            .build()
    }
}

/** Runs every task on the thread that submits it. */
private class InlineExecutor : AbstractExecutorService() {
    override fun execute(command: Runnable) = command.run()

    override fun shutdown() = Unit

    override fun shutdownNow(): List<Runnable> = emptyList()

    override fun isShutdown(): Boolean = false

    override fun isTerminated(): Boolean = false

    override fun awaitTermination(timeout: Long, unit: TimeUnit): Boolean = true
}
