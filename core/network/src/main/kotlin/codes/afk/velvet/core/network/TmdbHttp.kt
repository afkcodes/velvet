package codes.afk.velvet.core.network

import java.io.File
import java.net.HttpURLConnection.HTTP_NOT_MODIFIED
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.OkHttpClient

/**
 * The folder TMDB's answers are kept in, which the application provides: the device may empty it when short of room.
 */
@Qualifier @Retention(AnnotationRetention.RUNTIME) public annotation class TmdbCacheFolder

/** The most the kept answers may take; the ones read longest ago go first. */
internal const val TMDB_CACHE_BYTES = 10L * 1024 * 1024

private const val KEPT_DAYS = 7
private val TMDB_TIMEOUT = Duration.ofSeconds(8)

/**
 * The client for TMDB, over the app's own ([base]): its name and no version in the User-Agent, no cookies, no redirects
 * (the token goes to TMDB alone), and answers kept in [folder] for a week, at most [TMDB_CACHE_BYTES] of them.
 */
internal fun tmdbHttpClient(base: OkHttpClient, folder: File): OkHttpClient =
    base
        .newBuilder()
        .cache(Cache(folder, TMDB_CACHE_BYTES))
        .followRedirects(false)
        .addInterceptor(anonymous())
        .addNetworkInterceptor(keptForAWeek())
        .callTimeout(TMDB_TIMEOUT)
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
