package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.network.TmdbCredit
import codes.afk.velvet.core.network.TmdbKind
import codes.afk.velvet.core.network.TmdbPerson
import codes.afk.velvet.core.network.TmdbSource
import java.io.IOException

/** TMDB in memory: it answers what it was told to, and remembers every call. */
internal class FakeTmdbSource : TmdbSource {
    val calls = mutableListOf<String>()
    val tokens = mutableSetOf<String>()
    var checks: Outcome<Unit> = Outcome.Success(Unit)
    var finds: Outcome<Int> = Outcome.Failure(DomainError.NotFound)
    var casts: Outcome<List<TmdbCredit>> = Outcome.Success(emptyList())
    var people: Outcome<TmdbPerson> = Outcome.Failure(DomainError.NotFound)
    var imdbIds: Outcome<String> = Outcome.Failure(DomainError.NotFound)
    var forgetFails: IOException? = null

    private fun <T> call(token: String, what: String, answer: Outcome<T>): Outcome<T> {
        tokens += token
        calls += what
        return answer
    }

    override suspend fun check(token: String) = call(token, "check", checks)

    override suspend fun find(token: String, kind: TmdbKind, imdbId: String) = call(token, "find $kind $imdbId", finds)

    override suspend fun cast(token: String, kind: TmdbKind, id: Int) = call(token, "cast $kind $id", casts)

    override suspend fun episodeCast(token: String, seriesId: Int, season: Int, episode: Int) =
        call(token, "episode $seriesId $season $episode", casts)

    override suspend fun person(token: String, id: Int) = call(token, "person $id", people)

    override suspend fun imdbId(token: String, kind: TmdbKind, id: Int) = call(token, "imdb $kind $id", imdbIds)

    override suspend fun forget() {
        calls += "forget"
        forgetFails?.let { throw it }
    }
}
