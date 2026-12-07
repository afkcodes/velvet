package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.flatMap
import codes.afk.velvet.core.common.map
import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.datastore.TmdbTokenStore
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.EpisodeRef
import codes.afk.velvet.core.model.Person
import codes.afk.velvet.core.model.PersonTitle
import codes.afk.velvet.core.network.TmdbCredit
import codes.afk.velvet.core.network.TmdbKind
import codes.afk.velvet.core.network.TmdbPerson
import codes.afk.velvet.core.network.TmdbSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Who is in what, from TMDB with the viewer's own token (ADR 0019). Nothing is asked while there is no token: [cast]
 * and [videoCast] then have nobody in them, and a screen shows no cast at all ([available]).
 */
public interface CastRepository {
    /** Whether the viewer has given a token, so there is a cast to show. Follows changes. */
    public val available: Flow<Boolean>

    /** The cast of the movie or series [titleId]; nobody when TMDB does not know the title or it is of another kind. */
    public suspend fun cast(type: ContentType, titleId: String): Outcome<List<CastMember>>

    /** The cast of one video: a movie, or the episode [videoId] (`tt…:season:episode`) with its guests. */
    public suspend fun videoCast(type: ContentType, videoId: String): Outcome<List<CastMember>>

    /** The person [id] and what they were in. */
    public suspend fun person(id: Int): Outcome<Person>

    /** The IMDb id that Velvet's page for [title] goes by; [DomainError.NotFound] when the title has none. */
    public suspend fun titleId(title: PersonTitle): Outcome<String>
}

internal class DefaultCastRepository
@Inject
constructor(private val tmdb: TmdbSource, private val tokens: TmdbTokenStore) : CastRepository {
    override val available: Flow<Boolean> = tokens.token.map { it != null }.distinctUntilChanged()

    override suspend fun cast(type: ContentType, titleId: String): Outcome<List<CastMember>> =
        castOf(type, titleId) { token, kind, id -> tmdb.cast(token, kind, id) }

    override suspend fun videoCast(type: ContentType, videoId: String): Outcome<List<CastMember>> {
        val episode = EpisodeRef.of(videoId)
        return castOf(type, titleIdOf(videoId)) { token, kind, id ->
            if (kind == TmdbKind.Series && episode != null) tmdb.episodeCast(token, id, episode.season, episode.number)
            else tmdb.cast(token, kind, id)
        }
    }

    override suspend fun person(id: Int): Outcome<Person> {
        val token = token() ?: return Outcome.Failure(DomainError.Unauthorized)
        return tmdb.person(token, id).map { it.toModel() }
    }

    override suspend fun titleId(title: PersonTitle): Outcome<String> {
        val token = token()
        val kind = kindOf(title.type)
        return when {
            token == null -> Outcome.Failure(DomainError.Unauthorized)
            kind == null -> Outcome.Failure(DomainError.NotFound)
            else -> tmdb.imdbId(token, kind, title.tmdbId)
        }
    }

    private suspend fun token(): String? = tokens.token.first()?.reveal()

    /**
     * What [ask] says of the title, once TMDB's number for it is found; a title TMDB does not know has nobody. Traced
     * as `cast.lookup`, around TMDB's `tmdb.find` and the ask.
     */
    private suspend fun castOf(
        type: ContentType,
        titleId: String,
        ask: suspend (String, TmdbKind, Int) -> Outcome<List<TmdbCredit>>,
    ): Outcome<List<CastMember>> =
        tracedAsync("cast.lookup") {
            val token = token()
            val kind = kindOf(type)
            if (token == null || kind == null) return Outcome.Success(emptyList())
            val found = tmdb.find(token, kind, titleId).flatMap { ask(token, kind, it) }
            if (found == Outcome.Failure(DomainError.NotFound)) Outcome.Success(emptyList())
            else found.map { credits -> credits.map { it.toModel() } }
        }
}

private fun kindOf(type: ContentType): TmdbKind? =
    when (type) {
        ContentType.Movie -> TmdbKind.Movie
        ContentType.Series -> TmdbKind.Series
        else -> null
    }

private fun TmdbCredit.toModel() = CastMember(personId, name, character, photo)

private fun TmdbPerson.toModel() =
    Person(
        id,
        name,
        biography,
        photo,
        titles.map { title ->
            val type = if (title.kind == TmdbKind.Movie) ContentType.Movie else ContentType.Series
            PersonTitle(title.id, type, title.name, title.year, title.poster)
        },
    )
