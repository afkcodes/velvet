package codes.afk.velvet.core.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.TitleChoices
import codes.afk.velvet.core.model.TvFocusStyle
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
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

/** What the viewer set in the player and wants kept: the audio delay for this device, the rest per title. */
public interface PlayerChoicesStore {
    /** The choices; empty while none was made, or when the stored file could not be read. */
    public val choices: Flow<PlayerChoices>

    /** Replaces the choices with what [transform] makes of the current ones. Throws [java.io.IOException]. */
    public suspend fun update(transform: (PlayerChoices) -> PlayerChoices)
}

@Serializable
internal data class StoredPreferences(
    val quality: String = "",
    val audioLanguage: String? = null,
    val subtitleLanguage: String? = null,
    val subtitles: String = "",
    val matchFrameRate: Boolean = true,
    val resume: Boolean = true,
    val focusStyle: String = "",
)

@Serializable internal data class StoredSearches(val queries: List<String> = emptyList())

@Serializable internal data class StoredTitleChoices(val fit: String = "", val subtitleDelayMs: Int = 0)

@Serializable
internal data class StoredPlayerChoices(
    val audioDelayMs: Int = 0,
    val titles: Map<String, StoredTitleChoices> = emptyMap(),
)

private inline fun <reified E : Enum<E>> String.asEnum(default: E): E =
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
                resume = resume,
            ),
        focusStyle = focusStyle.asEnum(TvFocusStyle.Projector),
    )

internal fun AppPreferences.toStored(): StoredPreferences =
    StoredPreferences(
        quality = playback.quality.name,
        audioLanguage = playback.audioLanguage,
        subtitleLanguage = playback.subtitleLanguage,
        subtitles = playback.subtitles.name,
        matchFrameRate = playback.matchFrameRate,
        resume = playback.resume,
        focusStyle = focusStyle.name,
    )

internal fun StoredPlayerChoices.toModel(): PlayerChoices =
    PlayerChoices(
        audioDelayMs = audioDelayMs,
        titles = titles.mapValues { (_, it) -> TitleChoices(it.fit.asEnum(PictureFit.Fit), it.subtitleDelayMs) },
    )

internal fun PlayerChoices.toStored(): StoredPlayerChoices =
    StoredPlayerChoices(
        audioDelayMs = audioDelayMs,
        titles = titles.mapValues { (_, it) -> StoredTitleChoices(it.fit.name, it.subtitleDelayMs) },
    )

internal class DataStorePlayerChoicesStore(private val store: DataStore<StoredPlayerChoices>) : PlayerChoicesStore {
    override val choices: Flow<PlayerChoices> = store.data.map { it.toModel() }

    override suspend fun update(transform: (PlayerChoices) -> PlayerChoices) {
        store.updateData { transform(it.toModel()).toStored() }
    }
}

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

private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/** Plain JSON for [serializer]; a file that does not decode throws [CorruptionException], which the store survives. */
private class JsonSerializer<T>(private val serializer: KSerializer<T>, override val defaultValue: T) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T {
        val bytes = input.readBytes()
        if (bytes.isEmpty()) return defaultValue
        try {
            return json.decodeFromString(serializer, bytes.decodeToString())
        } catch (e: SerializationException) {
            throw CorruptionException("The file can't be read", e)
        }
    }

    override suspend fun writeTo(t: T, output: OutputStream) {
        output.write(json.encodeToString(serializer, t).encodeToByteArray())
    }
}

/**
 * A DataStore over the file [produceFile] returns, which DataStore calls on [scope] when it first reads or writes. A
 * file that does not decode is replaced by [defaultValue] and [onReset] is told, so it is never silent.
 */
private fun <T> plainDataStore(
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

internal fun recentSearchesStore(
    produceFile: () -> File,
    scope: CoroutineScope,
    onReset: () -> Unit,
): RecentSearchesStore =
    DataStoreRecentSearchesStore(
        plainDataStore(produceFile, StoredSearches.serializer(), StoredSearches(), scope, onReset)
    )

internal fun playerChoicesStore(
    produceFile: () -> File,
    scope: CoroutineScope,
    onReset: () -> Unit,
): PlayerChoicesStore =
    DataStorePlayerChoicesStore(
        plainDataStore(produceFile, StoredPlayerChoices.serializer(), StoredPlayerChoices(), scope, onReset)
    )
