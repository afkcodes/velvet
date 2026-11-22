package codes.afk.velvet.feature.streams

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Whether a release is ready to play now, when the Search API said so. */
internal enum class ReleaseStatus {
    Ready,
    NotCached,
}

/** A file size as a number and its unit, so the screen can set the unit smaller ("9.8 GB"). */
@Immutable internal data class SizeUi(val value: String, val unit: String)

/**
 * One release in the list. [lines] are what the add-on wrote about it (a file name, a size, tags), [badges] and
 * [source] come from the Search API when it answered. Nothing here can carry a link: the stream itself stays in the
 * ViewModel.
 */
@Immutable
internal data class StreamRowUi(
    val key: String,
    val title: String,
    val lines: ImmutableList<String>,
    val badges: ImmutableList<String>,
    val size: SizeUi?,
    val status: ReleaseStatus?,
    val source: String?,
)

/** The releases one add-on offered. */
@Immutable
internal data class StreamSection(val key: String, val addonName: String, val rows: ImmutableList<StreamRowUi>)

/** What the list shows. */
@Immutable
internal sealed interface StreamsContent {
    /** No add-on has answered yet: the screen draws placeholders where releases will be. */
    data object Loading : StreamsContent

    /**
     * Releases to choose from. [notices] ("No answer from Torrentio") say which add-ons failed without hiding the ones
     * that answered; [isSearching] is true while others are still being asked.
     */
    data class Loaded(
        val sections: ImmutableList<StreamSection>,
        val notices: ImmutableList<String>,
        val isSearching: Boolean,
    ) : StreamsContent

    /** Everyone answered and nobody has a release this app can play; [notices] say who did not answer. */
    data class Empty(val notices: ImmutableList<String>) : StreamsContent

    /** Every add-on that was asked failed to answer. */
    data class Failed(val notices: ImmutableList<String>) : StreamsContent
}

@Immutable
internal data class StreamsUiState(
    val title: String,
    /** "S2 · E3 · Live Free and Die" for an episode, once the add-on's detail is known. */
    val episode: String? = null,
    /** The title's backdrop (or poster), drawn very softly behind the list. */
    val backdrop: String? = null,
    val content: StreamsContent = StreamsContent.Loading,
) {
    companion object {
        val NoNotices: ImmutableList<String> = persistentListOf()
    }
}
