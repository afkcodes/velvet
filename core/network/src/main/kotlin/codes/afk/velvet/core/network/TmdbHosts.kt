package codes.afk.velvet.core.network

import java.io.IOException
import java.security.cert.CertificateException
import javax.net.ssl.SSLPeerUnverifiedException
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/** The address TMDB documents for its API. */
internal const val TMDB_DOCUMENTED = "https://api.themoviedb.org"

/** The same API on TMDB's other domain, where its pictures are. TMDB does not document it (ADR 0019). */
private const val TMDB_SPARE = "https://api.tmdb.org"

/**
 * Asks TMDB at the address it documents, and at its [spare] one only when the [documented] one cannot be reached: the
 * connection is refused, reset or times out, or the name is not found. Any HTTP answer is the answer, whatever it says,
 * and an address with a certificate that is not valid is not tried another way. The address that answered is asked
 * first from then on, until the app closes or it cannot be reached either.
 */
internal class TmdbHosts(
    private val documented: HttpUrl = TMDB_DOCUMENTED.toHttpUrl(),
    private val spare: HttpUrl = TMDB_SPARE.toHttpUrl(),
) : Interceptor {
    @Volatile private var answering = documented

    override fun intercept(chain: Interceptor.Chain): Response {
        val first = answering
        return try {
            chain.proceed(chain.request().at(first))
        } catch (e: IOException) {
            // A cancelled call, or one out of time, is over: the other address is not for it.
            if (chain.call().isCanceled() || !e.isUnreachable()) throw e
            val second = if (first == documented) spare else documented
            chain.proceed(chain.request().at(second)).also { answering = second }
        }
    }
}

private fun Request.at(address: HttpUrl): Request {
    val moved = url.newBuilder().scheme(address.scheme).host(address.host).port(address.port).build()
    return newBuilder().url(moved).build()
}

/** Whether nothing answered. A certificate that is not valid means something did, and it was not TMDB. */
internal fun IOException.isUnreachable(): Boolean =
    generateSequence<Throwable>(this) { it.cause }
        .none { it is CertificateException || it is SSLPeerUnverifiedException }
