package codes.afk.velvet.core.data

import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.ReceiveTurbine
import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.addons.AddonTimeouts
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.database.VelvetDatabase
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.network.HttpFetcher
import codes.afk.velvet.core.network.createHttpClient
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.manifest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import org.junit.Assert.assertTrue

/**
 * Everything a repository test needs: a real in-memory database, a real [AddonClient] talking HTTP to a local
 * MockWebServer (no real network), a fixed clock and a fake logger. Add-ons live at `/{name}/` on the server, so the
 * server's request log shows which add-on was asked for what.
 */
internal class Harness(timeouts: AddonTimeouts = AddonTimeouts()) {
    val server = MockWebServer()
    val logger = FakeLogger()
    val clock = FixedClock()
    val database: VelvetDatabase = VelvetDatabase.inMemory(ApplicationProvider.getApplicationContext())
    val client = AddonClient(HttpFetcher(createHttpClient("test", logger), Dispatchers.IO), timeouts)

    private val routes = ConcurrentHashMap<String, MockResponse>()
    private val paths = CopyOnWriteArrayList<String>()

    /** The paths requested so far, with the query (`/a/catalog/movie/top.json`, `/api/v1/search?type=movie&id=tt1`). */
    val requested: List<String>
        get() = paths.toList()

    fun start() {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val target = request.url.encodedPath + (request.url.encodedQuery?.let { "?$it" } ?: "")
                    paths += target
                    return routes[target] ?: MockResponse.Builder().code(404).body("{}").build()
                }
            }
        server.start()
    }

    fun stop() {
        server.close()
        database.close()
    }

    /**
     * Answers GET [path] with [body] and [code], after [delayMillis] so a test can see what shows before it arrives.
     */
    fun route(path: String, body: String, code: Int = 200, delayMillis: Long = 0) {
        routes[path] =
            MockResponse.Builder().code(code).body(body).headersDelay(delayMillis, TimeUnit.MILLISECONDS).build()
    }

    /** Makes GET [path] never answer, so the request times out. */
    fun stall(path: String) {
        routes[path] = MockResponse.Builder().onResponseStart(SocketEffect.Stall).build()
    }

    fun requestsTo(pathPrefix: String): Int = paths.count { it.startsWith(pathPrefix) }

    /** An add-on served by this server under `/{name}/`, with the given catalogs, resources and types. */
    fun addon(
        name: String,
        catalogs: List<CatalogDefinition> = emptyList(),
        resources: List<ResourceKind> = listOf(ResourceKind.Catalog, ResourceKind.Meta, ResourceKind.Stream),
        isAiostreams: Boolean = false,
    ): Addon = Addon(urlOf(name), manifest(name, resources = resources, catalogs = catalogs), isAiostreams)

    fun urlOf(name: String): AddonUrl = checkNotNull(AddonUrl.parse(server.url("/$name/manifest.json").toString()))

    /** The server's own address, where a fake AIOStreams account points. */
    fun serverRoot(): String = server.url("/").toString().trimEnd('/')
}

/** A catalog page as an add-on sends it. */
internal fun catalogJson(vararg ids: String, freshness: String = ""): String =
    """{"metas":[${ids.joinToString(",") { """{"id":"$it","type":"movie","name":"Title $it"}""" }}]$freshness}"""

/** The freshness fields an add-on puts beside its answer. */
internal fun freshnessJson(maxAge: Long? = null, revalidate: Long? = null, error: Long? = null): String =
    listOfNotNull(
            maxAge?.let { """"cacheMaxAge":$it""" },
            revalidate?.let { """"staleRevalidate":$it""" },
            error?.let { """"staleError":$it""" },
        )
        .joinToString(prefix = ",", separator = ",")

/** Skips emissions until one matches [predicate]; fails the test if the flow ends or stalls first. */
internal suspend fun <T> ReceiveTurbine<T>.awaitMatching(predicate: (T) -> Boolean): T {
    while (true) {
        val item = awaitItem()
        if (predicate(item)) return item
    }
}

internal fun <T> Outcome<T>.value(): T = (this as Outcome.Success).value

internal fun Outcome<*>.error(): DomainError = (this as Outcome.Failure).error

internal fun assertSuccess(outcome: Outcome<*>) =
    assertTrue("expected success but was $outcome", outcome is Outcome.Success)
