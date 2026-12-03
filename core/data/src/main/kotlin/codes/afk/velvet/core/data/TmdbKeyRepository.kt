package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.datastore.TmdbTokenStore
import codes.afk.velvet.core.model.TmdbToken
import codes.afk.velvet.core.network.TmdbSource
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val TAG = "Tmdb"

/** What became of a token the viewer entered. */
public enum class TmdbKeyAnswer {
    /** TMDB took it, and it is stored. */
    Saved,

    /** What was entered does not look like a token. */
    NotAToken,

    /** It is TMDB's short API key, which only works in a URL; the longer token beside it is needed. */
    ShortKey,

    /** TMDB does not take it. */
    Refused,

    /** TMDB could not be asked. */
    Unreachable,

    /** The device could not store it. */
    NotStored,
}

/**
 * The viewer's TMDB token (ADR 0019), a secret: it goes in with [set] and never comes out to a screen, which only
 * learns that there is one.
 */
public interface TmdbKeyRepository {
    /** Whether a token is stored. Follows changes. */
    public val hasKey: Flow<Boolean>

    /** Asks TMDB whether it takes the token in [entered], and stores it only then. */
    public suspend fun set(entered: String): TmdbKeyAnswer

    /** Forgets the token and everything TMDB answered. Fails with [DomainError.Storage] when the device cannot. */
    public suspend fun forget(): Outcome<Unit>
}

internal class DefaultTmdbKeyRepository
@Inject
constructor(
    private val tmdb: TmdbSource,
    private val tokens: TmdbTokenStore,
    private val logger: Logger,
) : TmdbKeyRepository {
    override val hasKey: Flow<Boolean> = tokens.token.map { it != null }.distinctUntilChanged()

    override suspend fun set(entered: String): TmdbKeyAnswer {
        val token = TmdbToken.parse(entered)
        return when {
            token != null -> check(token)
            TmdbToken.isApiKey(entered) -> TmdbKeyAnswer.ShortKey
            else -> TmdbKeyAnswer.NotAToken
        }
    }

    private suspend fun check(token: TmdbToken): TmdbKeyAnswer =
        when (val answer = tmdb.check(token.reveal())) {
            is Outcome.Success ->
                if (storage { tokens.set(token) } is Outcome.Success) TmdbKeyAnswer.Saved else TmdbKeyAnswer.NotStored
            is Outcome.Failure ->
                if (answer.error == DomainError.Unauthorized) TmdbKeyAnswer.Refused else TmdbKeyAnswer.Unreachable
        }

    override suspend fun forget(): Outcome<Unit> {
        val forgotten = storage { tokens.set(null) }
        // The answers go too, as TMDB's terms ask; they run out by themselves in a week should that fail.
        if (forgotten is Outcome.Success) {
            try {
                tmdb.forget()
            } catch (e: IOException) {
                logger.warn(TAG, "The answers kept could not be forgotten: ${e.javaClass.simpleName}")
            }
        }
        return forgotten
    }
}
