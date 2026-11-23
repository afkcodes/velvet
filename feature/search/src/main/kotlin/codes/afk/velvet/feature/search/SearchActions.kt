package codes.afk.velvet.feature.search

import androidx.compose.runtime.Stable
import codes.afk.velvet.core.data.CardMenuControls
import codes.afk.velvet.core.model.MetaPreview

/**
 * Everything the user can do in Search, as the screens call it. The route implements it with the ViewModel and the
 * app's navigation; a test implements it by recording.
 */
@Stable
internal interface SearchActions : CardMenuControls {
    /** The text of the field changed: typed, pasted, or built from the TV's letters. */
    fun onQueryChange(text: String)

    /** The field was emptied with its clear button. */
    fun onClear()

    /** The keyboard's search key, or OK on the TV's letter grid. */
    fun onSubmit()

    /** A title was chosen from the results. */
    fun onOpen(title: MetaPreview)

    /** Play on the top result: the best release of what it plays starts. */
    fun onPlay(title: MetaPreview)

    /** My List on the top result: it goes into the list, or out of it. */
    fun onToggleTopList()

    /** A recent search was chosen: it fills the field. */
    fun onRecent(text: String)

    /** A "Did you mean" alternative was chosen: it fills the field and searches. */
    fun onSuggestion(text: String)

    /** A genre's tile was chosen: its catalog opens on that genre (See all). */
    fun onBrowse(tile: BrowseTile)

    /** Try again under the results: the catalogs that did not answer are asked again, and nothing else. */
    fun onRetryMissed()

    fun onForgetRecent(text: String)

    fun onClearRecent()
}
