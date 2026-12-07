package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.common.tracedAsync
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.coroutines.executeAsync

/** The trace label of a request whose caller names none. */
private const val HTTP_LABEL = "http"

/**
 * Fetches JSON over HTTP and reports every expected failure as an [Outcome.Failure] with a [DomainError]; it never
 * throws except to propagate cancellation. Cancelling the caller cancels the request. Main-safe: reading and parsing
 * run on [ioDispatcher], and so does the first call of [client], which may build the HTTP client (that loads the TLS
 * stack, which is slow): a fetcher can be created on the main thread without paying for it there.
 *
 * Each request is traced under the label its caller gives (`addon.stream`): the whole call as an async section, and on
 * the fetcher's thread `<label>.body` (reading the body) and `<label>.decode` (reading what it says).
 */
public class HttpFetcher(
    private val client: () -> OkHttpClient,
    private val ioDispatcher: CoroutineDispatcher,
) {
    /** A fetcher over a client that already exists. */
    public constructor(client: OkHttpClient, ioDispatcher: CoroutineDispatcher) : this({ client }, ioDispatcher)

    /**
     * GETs [url] with [headers] and decodes the body with [serializer], traced as [label] (a constant naming the kind
     * of request, never its address). Callers set their own timeout around it.
     */
    public suspend fun <T> getJson(
        url: String,
        serializer: DeserializationStrategy<T>,
        headers: Map<String, String> = emptyMap(),
        label: String = HTTP_LABEL,
    ): Outcome<T> = getText(url, headers, label) { body -> decode(body, serializer) }

    /**
     * GETs [url] with [headers] and hands the body's text to [read], on the fetcher's thread, for a caller that reads
     * only part of what comes (a title's detail without its episodes); traced as [label]. [read] reports what it can't
     * read as a failure; callers set their own timeout around it.
     */
    public suspend fun <T> getText(
        url: String,
        headers: Map<String, String> = emptyMap(),
        label: String = HTTP_LABEL,
        read: (String) -> Outcome<T>,
    ): Outcome<T> {
        val httpUrl = url.toHttpUrlOrNull() ?: return Outcome.Failure(DomainError.Parse("The request URL is invalid"))
        val request =
            Request.Builder().url(httpUrl).apply { headers.forEach { (name, value) -> header(name, value) } }.build()
        return tracedAsync(label) { withContext(ioDispatcher) { execute(request, label, read) } }
    }

    private suspend fun <T> execute(request: Request, label: String, read: (String) -> Outcome<T>): Outcome<T> =
        try {
            client().newCall(request).executeAsync().use { response ->
                val failure = httpFailure(response.code)
                if (failure != null) {
                    Outcome.Failure(failure)
                } else {
                    val body = traced({ "$label.body" }) { response.body.string() }
                    traced({ "$label.decode" }) { read(body) }
                }
            }
        } catch (e: IOException) {
            Outcome.Failure(e.toDomainError())
        }

    private fun <T> decode(body: String, serializer: DeserializationStrategy<T>): Outcome<T> =
        try {
            Outcome.Success(velvetJson.decodeFromString(serializer, body))
        } catch (e: SerializationException) {
            // The message quotes the input, which may hold stream links or tokens, so only the exception type is kept.
            Outcome.Failure(DomainError.Parse("Could not read the response (${e.javaClass.simpleName})"))
        }
}
