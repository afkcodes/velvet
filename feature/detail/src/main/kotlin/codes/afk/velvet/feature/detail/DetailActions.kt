package codes.afk.velvet.feature.detail

import androidx.compose.runtime.Stable
import codes.afk.velvet.core.model.MetaPreview

/**
 * Everything the user can do on a title's page, as the screens call it. The route implements it by handing each call to
 * the ViewModel or to the app (navigation); a test implements it by recording.
 */
@Stable
internal interface DetailActions {
    /** Play or Resume: start what [PlayUi] says, with its best release. */
    fun onPlay()

    /** Start episode [videoId] with its best release, from where the viewer stopped in it. */
    fun onPlayEpisode(videoId: String)

    /** Start the release of the sources row [key]. */
    fun onChooseSource(key: String)

    /** Show the sources of [filter]. */
    fun onSourceFilter(filter: SourceFilter)

    /** Show the episodes of season [number]. */
    fun onSeason(number: Int)

    /** Add the title to My List, or take it off. */
    fun onToggleMyList()

    /** Open the page of [title] ("More Drama"). */
    fun onOpenTitle(title: MetaPreview)

    /** The viewer has read that there is nothing to play. */
    fun onDismissNothingToPlay()

    /** Ask the add-ons again. */
    fun onRetry()

    /** Leave the page. */
    fun onBack()
}
