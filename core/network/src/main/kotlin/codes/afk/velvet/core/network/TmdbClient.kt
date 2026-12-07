package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.flatMap
import codes.afk.velvet.core.common.map
import kotlinx.serialization.DeserializationStrategy
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Where the API is, at the address TMDB documents; the HTTP client may go to its other one ([TmdbHosts]). */
private const val TMDB_URL = "$TMDB_DOCUMENTED/3"
private val ImdbTitleId = Regex("""tt\d{1,12}""")

/** The two kinds of title TMDB numbers: a movie and a series may have the same number. */
public enum class TmdbKind {
    Movie,
    Series,
}

/** Someone's part in a video. [photo] is a link to a small picture of them. */
public data class TmdbCredit(val personId: Int, val name: String, val character: String?, val photo: String?)

/** A person, with a link to a larger [photo] and the titles they were in, most popular first. */
public data class TmdbPerson(
    val id: Int,
    val name: String,
    val biography: String?,
    val photo: String?,
    val titles: List<TmdbTitle>,
)

/** A title someone was in, with a link to its [poster]. */
public data class TmdbTitle(val id: Int, val kind: TmdbKind, val name: String, val year: Int?, val poster: String?)

/**
 * Who is in what: TMDB, over the network. Every call takes the viewer's `token`, which is a secret. Each can fail with
 * [DomainError.Unauthorized] (TMDB does not take the token) and [DomainError.NotFound] (TMDB does not know the title).
 */
public interface TmdbSource {
    /** Whether TMDB takes [token]. Always asked anew, never answered from what is kept on the device. */
    public suspend fun check(token: String): Outcome<Unit>

    /** TMDB's number for the movie or series with this IMDb id. */
    public suspend fun find(token: String, kind: TmdbKind, imdbId: String): Outcome<Int>

    /** The cast of a movie, or of a whole series, in the order it is billed. */
    public suspend fun cast(token: String, kind: TmdbKind, id: Int): Outcome<List<TmdbCredit>>

    /** The cast of one episode: the regulars in it, then its guests. */
    public suspend fun episodeCast(token: String, seriesId: Int, season: Int, episode: Int): Outcome<List<TmdbCredit>>

    /** A person and what they were in. */
    public suspend fun person(token: String, id: Int): Outcome<TmdbPerson>

    /** The IMDb id of a title; [DomainError.NotFound] when it has none. */
    public suspend fun imdbId(token: String, kind: TmdbKind, id: Int): Outcome<String>

    /** Forgets the answers kept on the device. Throws [java.io.IOException] when it cannot. */
    public suspend fun forget()
}

/**
 * TMDB's API, version 3 (ADR 0019). The token goes in the `Authorization` header and nowhere else: never in a URL. A
 * call sends it, the ids it asks about and the app's name. [fetcher] keeps answers for a week (`tmdbHttpClient`), and
 * [clear] forgets them.
 */
public class TmdbClient(
    private val fetcher: HttpFetcher,
    private val clear: suspend () -> Unit,
    private val baseUrl: String = TMDB_URL,
) : TmdbSource {
    override suspend fun check(token: String): Outcome<Unit> =
        // Not kept: an answer kept for one token would vouch for another.
        get(token, "tmdb.check", "authentication", CheckJson.serializer(), mapOf("Cache-Control" to "no-store")).map {}

    override suspend fun find(token: String, kind: TmdbKind, imdbId: String): Outcome<Int> {
        if (!ImdbTitleId.matches(imdbId)) return Outcome.Failure(DomainError.NotFound)
        val found =
            get(token, "tmdb.find", "find/$imdbId", FindJson.serializer(), query = "external_source" to "imdb_id").map {
                it.id(kind)
            }
        return found.flatMap { it.orNotFound() }
    }

    override suspend fun cast(token: String, kind: TmdbKind, id: Int): Outcome<List<TmdbCredit>> {
        val path = if (kind == TmdbKind.Movie) "movie/$id/credits" else "tv/$id/aggregate_credits"
        return get(token, "tmdb.cast", path, CreditsJson.serializer()).map { it.toCredits() }
    }

    override suspend fun episodeCast(
        token: String,
        seriesId: Int,
        season: Int,
        episode: Int,
    ): Outcome<List<TmdbCredit>> =
        get(token, "tmdb.episodeCast", "tv/$seriesId/season/$season/episode/$episode/credits", CreditsJson.serializer())
            .map {
                it.toCredits()
            }

    override suspend fun person(token: String, id: Int): Outcome<TmdbPerson> =
        get(
                token,
                "tmdb.person",
                "person/$id",
                PersonJson.serializer(),
                query = "append_to_response" to "combined_credits",
            )
            .map {
                it.toPerson()
            }

    override suspend fun imdbId(token: String, kind: TmdbKind, id: Int): Outcome<String> {
        val path = if (kind == TmdbKind.Movie) "movie/$id/external_ids" else "tv/$id/external_ids"
        return get(token, "tmdb.externalIds", path, ExternalIdsJson.serializer()).flatMap { ids ->
            ids.imdbId?.takeIf { ImdbTitleId.matches(it) }.orNotFound()
        }
    }

    override suspend fun forget(): Unit = clear()

    /** GETs [path] with the [token], traced as [label]: what is asked, never the title or the person asked about. */
    private suspend fun <T> get(
        token: String,
        label: String,
        path: String,
        serializer: DeserializationStrategy<T>,
        headers: Map<String, String> = emptyMap(),
        query: Pair<String, String>? = null,
    ): Outcome<T> {
        val url = "$baseUrl/$path".toHttpUrl().newBuilder()
        query?.let { (name, value) -> url.addQueryParameter(name, value) }
        return fetcher.getJson(
            url.build().toString(),
            serializer,
            headers + ("Authorization" to "Bearer $token"),
            label,
        )
    }
}

private fun <T : Any> T?.orNotFound(): Outcome<T> =
    if (this == null) Outcome.Failure(DomainError.NotFound) else Outcome.Success(this)
