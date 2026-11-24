package codes.afk.velvet.core.datastore

import androidx.datastore.core.DataStore
import codes.afk.velvet.core.model.IntroTimings
import codes.afk.velvet.core.model.SkipSpan
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

// What the timing database said of each episode played, so a second play asks nobody (ADR 0018): plain JSON like the
// other caches (see PlainStores.kt), in its own file. Keys are `imdbId:season:episode`: a public id, never a link.

/** What the database knew of an episode ([timings] is empty when it knew none), and when it was asked. */
public data class CachedIntroTimings(val timings: IntroTimings, val at: Instant)

/** The remembered answers, by `imdbId:season:episode`, the one stored longest ago first. */
public interface IntroTimingsStore {
    /** The answers; empty while none was kept, or when the stored file could not be read. */
    public val entries: Flow<Map<String, CachedIntroTimings>>

    /** Replaces the answers with what [transform] makes of the current ones. Throws [java.io.IOException]. */
    public suspend fun update(transform: (Map<String, CachedIntroTimings>) -> Map<String, CachedIntroTimings>)
}

@Serializable internal data class StoredSpan(val start: Long, val end: Long? = null)

@Serializable
internal data class StoredIntroTimings(val at: Long, val intro: StoredSpan? = null, val recap: StoredSpan? = null)

@Serializable internal data class StoredIntroTimingsFile(val episodes: Map<String, StoredIntroTimings> = emptyMap())

private fun StoredSpan.toModel() = SkipSpan(start, end)

private fun SkipSpan.toStored() = StoredSpan(startMs, endMs)

private fun StoredIntroTimings.toModel() =
    CachedIntroTimings(IntroTimings(intro?.toModel(), recap?.toModel()), Instant.ofEpochMilli(at))

private fun CachedIntroTimings.toStored() =
    StoredIntroTimings(at.toEpochMilli(), timings.intro?.toStored(), timings.recap?.toStored())

internal fun StoredIntroTimingsFile.toModel(): Map<String, CachedIntroTimings> = episodes.mapValues { (_, it) ->
    it.toModel()
}

internal fun Map<String, CachedIntroTimings>.toStored() = StoredIntroTimingsFile(mapValues { (_, it) -> it.toStored() })

internal class DataStoreIntroTimingsStore(private val store: DataStore<StoredIntroTimingsFile>) : IntroTimingsStore {
    override val entries: Flow<Map<String, CachedIntroTimings>> = store.data.map { it.toModel() }

    override suspend fun update(transform: (Map<String, CachedIntroTimings>) -> Map<String, CachedIntroTimings>) {
        store.updateData { transform(it.toModel()).toStored() }
    }
}

internal fun introTimingsStore(produceFile: () -> File, scope: CoroutineScope, onReset: () -> Unit): IntroTimingsStore =
    DataStoreIntroTimingsStore(
        plainDataStore(produceFile, StoredIntroTimingsFile.serializer(), StoredIntroTimingsFile(), scope, onReset)
    )
