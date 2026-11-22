package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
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
}
