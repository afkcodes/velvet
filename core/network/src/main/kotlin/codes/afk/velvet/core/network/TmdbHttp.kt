package codes.afk.velvet.core.network

import java.io.File
import java.net.HttpURLConnection.HTTP_NOT_MODIFIED
import java.time.Duration
import java.util.concurrent.TimeUnit
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.OkHttpClient

/** The most the kept answers may take; the ones read longest ago go first. */
internal const val TMDB_CACHE_BYTES = 10L * 1024 * 1024

private const val KEPT_DAYS = 7
// Short enough that an address that does not answer leaves time for the other.
private val TMDB_CONNECT_TIMEOUT = Duration.ofSeconds(3)
private val TMDB_READ_TIMEOUT = Duration.ofSeconds(4)
private val TMDB_CALL_TIMEOUT = Duration.ofSeconds(12)

/**
 * The client for TMDB, over the app's own ([base]): its two addresses ([hosts]), its name and no version in the
 * User-Agent, no cookies, no redirects (the token goes to TMDB alone), and answers kept in [folder] for a week, at most
 * [TMDB_CACHE_BYTES] of them. Each address's answers are kept apart, as a URL's are.
 */
internal fun tmdbHttpClient(base: OkHttpClient, folder: File, hosts: TmdbHosts = TmdbHosts()): OkHttpClient =
    base
        .newBuilder()
        // Before the app's own interceptors, so the log has a line for each address asked.
        .apply { interceptors().add(0, hosts) }
        .cache(Cache(folder, TMDB_CACHE_BYTES))
        .followRedirects(false)
        .addInterceptor(anonymous())
        .addNetworkInterceptor(keptForAWeek())
        .connectTimeout(TMDB_CONNECT_TIMEOUT)
        .readTimeout(TMDB_READ_TIMEOUT)
        .callTimeout(TMDB_CALL_TIMEOUT)
        .build()

/**
 * Says of each answer that it may be kept for a week, whatever TMDB says. `Vary` is taken off every answer, for a cache
 * writes the request headers it names beside the answer, and one of them is the token.
 */
private fun keptForAWeek() = Interceptor { chain ->
    val response = chain.proceed(chain.request())
    val kept = response.newBuilder().removeHeader("Vary").removeHeader("Pragma").removeHeader("Set-Cookie")
    if (response.isSuccessful || response.code == HTTP_NOT_MODIFIED) {
        val week = CacheControl.Builder().maxAge(KEPT_DAYS, TimeUnit.DAYS).build()
        kept.header("Cache-Control", week.toString()).removeHeader("Expires")
    }
    kept.build()
}
