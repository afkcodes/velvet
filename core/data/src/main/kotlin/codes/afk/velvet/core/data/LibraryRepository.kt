package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.LibraryEntry
import codes.afk.velvet.core.model.MetaPreview
import kotlinx.coroutines.flow.Flow

/** The titles the user saved. */
public interface LibraryRepository {
    /** The saved titles, most recently saved first. */
    public val titles: Flow<List<LibraryEntry>>

    /** Whether title [id] is saved, following changes. */
    public fun isSaved(type: ContentType, id: String): Flow<Boolean>

    /** Saves [title], stamped with the current time; saving a saved title moves it to the front. */
    public suspend fun save(title: MetaPreview): Outcome<Unit>

    /** Removes title [id]; removing one that isn't saved succeeds. */
    public suspend fun remove(type: ContentType, id: String): Outcome<Unit>
}
