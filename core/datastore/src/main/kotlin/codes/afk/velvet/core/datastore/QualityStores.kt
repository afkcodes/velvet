package codes.afk.velvet.core.datastore

import androidx.datastore.core.DataStore
import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

// The best quality of each video the viewer's add-ons offered, kept so Home's hero has its badges at once after a cold
// start: plain JSON like the other caches (see PlainStores.kt), in its own file. Keys are `type:videoId`, never links.

/** What the add-ons offered for a video, and when it was found out. */
public data class CachedQuality(val summary: QualitySummary, val at: Instant)

/** The remembered answers, by `type:videoId`, the one stored longest ago first. */
public interface QualityStore {
    /** The answers; empty while none was kept, or when the stored file could not be read. */
    public val entries: Flow<Map<String, CachedQuality>>

    /** Replaces the answers with what [transform] makes of the current ones. Throws [java.io.IOException]. */
    public suspend fun update(transform: (Map<String, CachedQuality>) -> Map<String, CachedQuality>)
}

@Serializable
internal data class StoredQuality(
    val at: Long,
    val resolution: String = "",
    val dynamicRange: String = "",
    val audio: String = "",
    val captions: Boolean = false,
)

@Serializable internal data class StoredQualities(val videos: Map<String, StoredQuality> = emptyMap())

private inline fun <reified E : Enum<E>> String.asEnumOrNull(): E? = enumValues<E>().firstOrNull { it.name == this }

private fun StoredQuality.toModel() =
    CachedQuality(
        QualitySummary(
            resolution = resolution.asEnumOrNull<Resolution>(),
            dynamicRange = dynamicRange.asEnumOrNull<DynamicRange>(),
            audio = audio.asEnumOrNull<AudioFormat>(),
            captions = captions,
        ),
        Instant.ofEpochMilli(at),
    )

private fun CachedQuality.toStored() =
    StoredQuality(
        at = at.toEpochMilli(),
        resolution = summary.resolution?.name.orEmpty(),
        dynamicRange = summary.dynamicRange?.name.orEmpty(),
        audio = summary.audio?.name.orEmpty(),
        captions = summary.captions,
    )

internal fun StoredQualities.toModel(): Map<String, CachedQuality> = videos.mapValues { (_, it) -> it.toModel() }

internal fun Map<String, CachedQuality>.toStored() = StoredQualities(mapValues { (_, it) -> it.toStored() })

internal class DataStoreQualityStore(private val store: DataStore<StoredQualities>) : QualityStore {
    override val entries: Flow<Map<String, CachedQuality>> = store.data.map { it.toModel() }

    override suspend fun update(transform: (Map<String, CachedQuality>) -> Map<String, CachedQuality>) {
        store.updateData { transform(it.toModel()).toStored() }
    }
}

internal fun qualityStore(produceFile: () -> File, scope: CoroutineScope, onReset: () -> Unit): QualityStore =
    DataStoreQualityStore(plainDataStore(produceFile, StoredQualities.serializer(), StoredQualities(), scope, onReset))
