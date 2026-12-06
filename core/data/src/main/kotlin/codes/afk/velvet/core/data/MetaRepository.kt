package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaSummary
import kotlinx.coroutines.flow.Flow

/** The detail of a title, from the first installed add-on that can answer. */
public interface MetaRepository {
    /**
     * The detail of title [id]. Emits the cached detail first when it is fresh or stale, then the refreshed one when
     * the add-on's answer differs. The add-ons that serve [type] and [id] are asked one after another in the user's
     * order and the first that answers wins. When nothing can be shown (no cache, or the cache is too old and the
     * refresh failed) it emits a single failure.
     */
    public fun meta(type: ContentType, id: String): Flow<Outcome<MetaDetail>>

    /**
     * What a card or a hero shows of title [id], with its video [videoId] when one is asked about (an episode being
     * watched), read without the rest of its episodes: from memory, else from the cache while it is fresh or stale,
     * else from the add-ons as [meta] asks them (and cached for the next time). Null when nobody can say. Callers
     * asking about the same title at once share one request, which is given up once none of them waits for it.
     */
    public suspend fun summary(type: ContentType, id: String, videoId: String? = null): MetaSummary?

    /** [summary] when it is known without asking an add-on (in memory, or cached and not expired); null otherwise. */
    public suspend fun knownSummary(type: ContentType, id: String, videoId: String? = null): MetaSummary?
}
