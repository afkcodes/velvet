package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.Logger
import java.io.IOException
import java.time.Duration
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

private const val TAG = "Http"

private val CONNECT_TIMEOUT = Duration.ofSeconds(5)
private val IO_TIMEOUT = Duration.ofSeconds(10)

/** A backstop; callers apply their own, shorter per-request timeouts (ENGINEERING_STANDARDS.md, "Coroutines"). */
private val CALL_TIMEOUT = Duration.ofSeconds(20)

/**
 * The app's single OkHttp client, so connections and caches are shared. It identifies itself as `Velvet/<appVersion>`
 * and nothing else, and logs one redacted line per request through [logger].
 */
public fun createHttpClient(appVersion: String, logger: Logger): OkHttpClient =
    OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT)
        .readTimeout(IO_TIMEOUT)
        .writeTimeout(IO_TIMEOUT)
        .callTimeout(CALL_TIMEOUT)
        .addInterceptor(userAgent("Velvet/$appVersion"))
        .addInterceptor(RedactedLoggingInterceptor(logger))
        .build()

private fun userAgent(value: String) = Interceptor { chain ->
    chain.proceed(chain.request().newBuilder().header("User-Agent", value).build())
}

/**
 * Logs the method, host and status of each call; the path and query never reach the log (manifest URLs are secrets).
 */
private class RedactedLoggingInterceptor(private val logger: Logger) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val call = "${request.method} ${redact(request.url)}"
        val response =
            try {
                chain.proceed(request)
            } catch (e: IOException) {
                logger.warn(TAG, "$call failed: ${e.javaClass.simpleName}")
                throw e
            }
        logger.debug(
            TAG,
            "$call -> ${response.code} (${response.receivedResponseAtMillis - response.sentRequestAtMillis} ms)",
        )
        return response
    }
}
