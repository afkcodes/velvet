package codes.afk.velvet.core.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.AddonCall
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.model.ParallelDownloading
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.SubtitleStyle
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

// What the viewer chose and what they searched for: nothing here is a secret or a link, so these files are plain
// JSON. Values that no longer parse fall back to their defaults instead of failing the file.

/** What the viewer chose in Settings. */
public interface PreferencesStore {
    /** The choices; the defaults while none was made, or when the stored file could not be read. */
    public val preferences: Flow<AppPreferences>

    /**
     * Replaces the choices with what [transform] makes of the current ones. Throws [java.io.IOException] on failure.
     */
    public suspend fun update(transform: (AppPreferences) -> AppPreferences)
}

/** The searches the viewer made, newest first. */
public interface RecentSearchesStore {
    /** The recent queries, newest first; empty when none, or when the stored file could not be read. */
    public val queries: Flow<List<String>>

    /** Replaces the list with what [transform] makes of the current one. Throws [java.io.IOException] on failure. */
    public suspend fun update(transform: (List<String>) -> List<String>)
}

/**
 * How each add-on has been answering: its recent calls, by add-on key (a hash, never the link). Plain JSON in
 * DataStore, not Room: a small rolling record with no schema.
 */
public interface AddonHealthStore {
    /** The recorded calls of every add-on, oldest first; empty when none, or when the stored file could not be read. */
    public val calls: Flow<Map<AddonKey, List<AddonCall>>>

    /** Replaces the record with what [transform] makes of the current one. Throws [java.io.IOException] on failure. */
    public suspend fun update(transform: (Map<AddonKey, List<AddonCall>>) -> Map<AddonKey, List<AddonCall>>)
}

@Serializable internal data class StoredCall(val at: Long, val answered: Boolean, val millis: Long)

@Serializable internal data class StoredHealth(val addons: Map<String, List<StoredCall>> = emptyMap())

@Serializable
internal data class StoredPreferences(
    val quality: String = "",
    val audioLanguage: String? = null,
    val subtitleLanguage: String? = null,
    val subtitles: String = "",
    val matchFrameRate: Boolean = true,
    /** Stored as `resume` since the setting began, so a file written then reads as it was set. */
    @SerialName("resume") val askBeforeResuming: Boolean = true,
    /** Absent from files written before the intro timings choice: they read as on. */
    val findIntroTimings: Boolean = true,
    /** Absent from files written before the step-down choice: they read as switching automatically. */
    val stepDown: String = "",
    /** Absent from files written before the subtitle style page: they read as the default style. */
    val subtitleStyle: StoredSubtitleStyle = StoredSubtitleStyle(),
    /** Absent from files written before the storage buffer: they read as its default. */
    val storageBuffer: String = "",
    /** Absent from files written before parallel downloading: they read as its default. */
    val parallelDownloading: String = "",
    /**
     * Absent from files written before Hanji: they read as Ink. So does `Paper`, the light paper removed on 2026-12-08:
     * a name no longer among the papers reads as the default.
     */
    val paper: String = "",
    /** Absent from files written before Hanji: they read as Scarlet. */
    val accent: String = "",
)

/** The subtitle style by its choices' names, so a choice that no longer exists reads as its default. */
@Serializable
internal data class StoredSubtitleStyle(
    val size: String = "",
    val color: String = "",
    val edge: String = "",
    val boxDarkness: String = "",
    val height: String = "",
    val keepClearOfControls: Boolean = true,
)

@Serializable internal data class StoredSearches(val queries: List<String> = emptyList())

internal inline fun <reified E : Enum<E>> String.asEnum(default: E): E =
    enumValues<E>().firstOrNull { it.name == this } ?: default

internal fun StoredPreferences.toModel(): AppPreferences =
    AppPreferences(
        playback =
            PlaybackPreferences(
                quality = quality.asEnum(PreferredQuality.Best),
                audioLanguage = audioLanguage,
                subtitleLanguage = subtitleLanguage,
                subtitles = subtitles.asEnum(SubtitleMode.WhenNeeded),
                matchFrameRate = matchFrameRate,
                askBeforeResuming = askBeforeResuming,
                findIntroTimings = findIntroTimings,
                stepDown = stepDown.asEnum(StepDownMode.Automatic),
                storageBuffer = storageBuffer.asEnum(StorageBufferSize.Two),
                parallelDownloading = parallelDownloading.asEnum(ParallelDownloading.Automatic),
            ),
        appearance = Appearance(paper.asEnum(PaperChoice.Ink), accent.asEnum(AccentChoice.Scarlet)),
        subtitleStyle = subtitleStyle.toModel(),
    )

private fun StoredSubtitleStyle.toModel(): SubtitleStyle {
    val defaults = SubtitleStyle()
    return SubtitleStyle(
        size = size.asEnum(defaults.size),
        color = color.asEnum(defaults.color),
        edge = edge.asEnum(defaults.edge),
        boxDarkness = boxDarkness.asEnum(defaults.boxDarkness),
        height = height.asEnum(defaults.height),
        keepClearOfControls = keepClearOfControls,
    )
}

private fun SubtitleStyle.toStored(): StoredSubtitleStyle =
    StoredSubtitleStyle(size.name, color.name, edge.name, boxDarkness.name, height.name, keepClearOfControls)

internal fun AppPreferences.toStored(): StoredPreferences =
    StoredPreferences(
        quality = playback.quality.name,
        audioLanguage = playback.audioLanguage,
        subtitleLanguage = playback.subtitleLanguage,
        subtitles = playback.subtitles.name,
        matchFrameRate = playback.matchFrameRate,
        askBeforeResuming = playback.askBeforeResuming,
        findIntroTimings = playback.findIntroTimings,
        stepDown = playback.stepDown.name,
        subtitleStyle = subtitleStyle.toStored(),
        storageBuffer = playback.storageBuffer.name,
        parallelDownloading = playback.parallelDownloading.name,
        paper = appearance.paper.name,
        accent = appearance.accent.name,
    )

internal class DataStorePreferencesStore(private val store: DataStore<StoredPreferences>) : PreferencesStore {
    override val preferences: Flow<AppPreferences> = store.data.map { it.toModel() }

    override suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        store.updateData { transform(it.toModel()).toStored() }
    }
}

internal class DataStoreRecentSearchesStore(private val store: DataStore<StoredSearches>) : RecentSearchesStore {
    override val queries: Flow<List<String>> = store.data.map { it.queries }

    override suspend fun update(transform: (List<String>) -> List<String>) {
        store.updateData { StoredSearches(transform(it.queries)) }
    }
}

internal class DataStoreAddonHealthStore(private val store: DataStore<StoredHealth>) : AddonHealthStore {
    override val calls: Flow<Map<AddonKey, List<AddonCall>>> = store.data.map { it.toModel() }

    override suspend fun update(transform: (Map<AddonKey, List<AddonCall>>) -> Map<AddonKey, List<AddonCall>>) {
        store.updateData { transform(it.toModel()).toStored() }
    }
}

private fun StoredHealth.toModel(): Map<AddonKey, List<AddonCall>> =
    addons.entries.associate { (key, calls) ->
        AddonKey(key) to calls.map { AddonCall(Instant.ofEpochMilli(it.at), it.answered, it.millis.milliseconds) }
    }

private fun Map<AddonKey, List<AddonCall>>.toStored(): StoredHealth =
    StoredHealth(
        entries.associate { (key, calls) ->
            key.value to calls.map { StoredCall(it.at.toEpochMilli(), it.answered, it.elapsed.inWholeMilliseconds) }
        }
    )

private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * Plain JSON for [serializer]; a file that does not decode throws [CorruptionException], which the store survives.
 * Traced as `store.read` and `store.write` with what the file holds (`StoredPreferences`).
 */
private class JsonSerializer<T>(private val serializer: KSerializer<T>, override val defaultValue: T) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T =
        traced({ "store.read ${serializer.traceName}" }) {
            val bytes = input.readBytes()
            if (bytes.isEmpty()) return defaultValue
            try {
                json.decodeFromString(serializer, bytes.decodeToString())
            } catch (e: SerializationException) {
                throw CorruptionException("The file can't be read", e)
            }
        }

    override suspend fun writeTo(t: T, output: OutputStream) {
        traced({ "store.write ${serializer.traceName}" }) {
            output.write(json.encodeToString(serializer, t).encodeToByteArray())
        }
    }
}

/** What a store's file holds, for a trace label: its type's name (`StoredPreferences`), never what is in it. */
internal val KSerializer<*>.traceName: String
    get() = descriptor.serialName.substringAfterLast('.')

/**
 * A DataStore over the file [produceFile] returns, which DataStore calls on [scope] when it first reads or writes. A
 * file that does not decode is replaced by [defaultValue] and [onReset] is told, so it is never silent.
 */
internal fun <T> plainDataStore(
    produceFile: () -> File,
    serializer: KSerializer<T>,
    defaultValue: T,
    scope: CoroutineScope,
    onReset: () -> Unit,
): DataStore<T> =
    DataStoreFactory.create(
        serializer = JsonSerializer(serializer, defaultValue),
        corruptionHandler =
            ReplaceFileCorruptionHandler {
                onReset()
                defaultValue
            },
        scope = scope,
        produceFile = produceFile,
    )

internal fun preferencesStore(produceFile: () -> File, scope: CoroutineScope, onReset: () -> Unit): PreferencesStore =
    DataStorePreferencesStore(
        plainDataStore(produceFile, StoredPreferences.serializer(), StoredPreferences(), scope, onReset)
    )

internal fun addonHealthStore(produceFile: () -> File, scope: CoroutineScope, onReset: () -> Unit): AddonHealthStore =
    DataStoreAddonHealthStore(plainDataStore(produceFile, StoredHealth.serializer(), StoredHealth(), scope, onReset))

internal fun recentSearchesStore(
    produceFile: () -> File,
    scope: CoroutineScope,
    onReset: () -> Unit,
): RecentSearchesStore =
    DataStoreRecentSearchesStore(
        plainDataStore(produceFile, StoredSearches.serializer(), StoredSearches(), scope, onReset)
    )
