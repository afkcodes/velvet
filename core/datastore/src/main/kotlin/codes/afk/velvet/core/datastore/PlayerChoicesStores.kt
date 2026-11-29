package codes.afk.velvet.core.datastore

import androidx.datastore.core.DataStore
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.PlayedRelease
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.TitleChoices
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

// What the viewer set in the player: plain JSON like the other choices (see PlainStores.kt), in its own file.

/**
 * What the viewer set in the player and wants kept: the audio delay, night mode and dialogue boost for this device, the
 * rest per title.
 */
public interface PlayerChoicesStore {
    /** The choices; empty while none was made, or when the stored file could not be read. */
    public val choices: Flow<PlayerChoices>

    /** Replaces the choices with what [transform] makes of the current ones. Throws [java.io.IOException]. */
    public suspend fun update(transform: (PlayerChoices) -> PlayerChoices)
}

/**
 * One title's choices. The fields added after the first version have defaults, so a file written before them reads as
 * "nothing picked": [subtitlesOff] says the subtitles were turned off, else [subtitleLanguage] names the language
 * picked.
 */
@Serializable
internal data class StoredTitleChoices(
    val fit: String = "",
    val subtitleDelayMs: Int = 0,
    val audioLanguage: String? = null,
    val subtitleLanguage: String? = null,
    val subtitlesOff: Boolean = false,
)

/** The release [videoId] last played on (see [PlayedRelease]); a list of these keeps their order, the latest last. */
@Serializable
internal data class StoredPlayedRelease(
    val videoId: String,
    val addon: String,
    val bingeGroup: String? = null,
    val fileName: String? = null,
    val name: String? = null,
    val sizeBytes: Long? = null,
)

@Serializable
internal data class StoredPlayerChoices(
    val audioDelayMs: Int = 0,
    val titles: Map<String, StoredTitleChoices> = emptyMap(),
    val nightMode: Boolean = false,
    val dialogueBoost: Boolean = false,
    val releases: List<StoredPlayedRelease> = emptyList(),
)

internal fun StoredPlayerChoices.toModel(): PlayerChoices =
    PlayerChoices(
        audioDelayMs = audioDelayMs,
        titles = titles.mapValues { (_, it) -> it.toModel() },
        nightMode = nightMode,
        dialogueBoost = dialogueBoost,
        releases =
            releases.associate {
                it.videoId to PlayedRelease(it.addon, it.bingeGroup, it.fileName, it.name, it.sizeBytes)
            },
    )

internal fun PlayerChoices.toStored(): StoredPlayerChoices =
    StoredPlayerChoices(
        audioDelayMs = audioDelayMs,
        titles = titles.mapValues { (_, it) -> it.toStored() },
        nightMode = nightMode,
        dialogueBoost = dialogueBoost,
        releases =
            releases.map { (videoId, it) ->
                StoredPlayedRelease(videoId, it.addon, it.bingeGroup, it.fileName, it.name, it.sizeBytes)
            },
    )

private fun StoredTitleChoices.toModel(): TitleChoices =
    TitleChoices(
        fit = fit.asEnum(PictureFit.Fit),
        subtitleDelayMs = subtitleDelayMs,
        audioLanguage = audioLanguage,
        subtitles = if (subtitlesOff) PickedSubtitles.Off else subtitleLanguage?.let(PickedSubtitles::InLanguage),
    )

private fun TitleChoices.toStored(): StoredTitleChoices =
    StoredTitleChoices(
        fit = fit.name,
        subtitleDelayMs = subtitleDelayMs,
        audioLanguage = audioLanguage,
        subtitleLanguage = (subtitles as? PickedSubtitles.InLanguage)?.code,
        subtitlesOff = subtitles == PickedSubtitles.Off,
    )

internal class DataStorePlayerChoicesStore(private val store: DataStore<StoredPlayerChoices>) : PlayerChoicesStore {
    override val choices: Flow<PlayerChoices> = store.data.map { it.toModel() }

    override suspend fun update(transform: (PlayerChoices) -> PlayerChoices) {
        store.updateData { transform(it.toModel()).toStored() }
    }
}

internal fun playerChoicesStore(
    produceFile: () -> File,
    scope: CoroutineScope,
    onReset: () -> Unit,
): PlayerChoicesStore =
    DataStorePlayerChoicesStore(
        plainDataStore(produceFile, StoredPlayerChoices.serializer(), StoredPlayerChoices(), scope, onReset)
    )
