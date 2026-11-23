package codes.afk.velvet.core.datastore

import androidx.datastore.core.DataStore
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.TitleChoices
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

// What the viewer set in the player: plain JSON like the other choices (see PlainStores.kt), in its own file.

/** What the viewer set in the player and wants kept: the audio delay for this device, the rest per title. */
public interface PlayerChoicesStore {
    /** The choices; empty while none was made, or when the stored file could not be read. */
    public val choices: Flow<PlayerChoices>

    /** Replaces the choices with what [transform] makes of the current ones. Throws [java.io.IOException]. */
    public suspend fun update(transform: (PlayerChoices) -> PlayerChoices)
}

@Serializable internal data class StoredTitleChoices(val fit: String = "", val subtitleDelayMs: Int = 0)

@Serializable
internal data class StoredPlayerChoices(
    val audioDelayMs: Int = 0,
    val titles: Map<String, StoredTitleChoices> = emptyMap(),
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

internal fun playerChoicesStore(
    produceFile: () -> File,
    scope: CoroutineScope,
    onReset: () -> Unit,
): PlayerChoicesStore =
    DataStorePlayerChoicesStore(
        plainDataStore(produceFile, StoredPlayerChoices.serializer(), StoredPlayerChoices(), scope, onReset)
    )
