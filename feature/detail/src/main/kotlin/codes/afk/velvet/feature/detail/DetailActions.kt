package codes.afk.velvet.feature.detail

import androidx.compose.runtime.Stable
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.sources.SourceFilter

/** Where a title's page leads: other titles, their catalog, and the people in it. */
internal interface TitleLinks {
    /** Open the page of [title] ("More Drama"). */
    fun onOpenTitle(title: MetaPreview)

    /** Open all of [target]'s catalog, on its genre. */
    fun onSeeAll(target: SeeAllTarget)

    /** Open the page of [person], someone in the cast. */
    fun onOpenPerson(person: CastMember)
}

/**
 * Everything the user can do on a title's page, as the screens call it. The route implements it by handing each call to
 * the ViewModel or to the app (navigation); a test implements it by recording.
 */
@Stable
internal interface DetailActions : TitleLinks {
    /** Play or Resume: start what [PlayUi] says, with its best release. */
    fun onPlay()

    /** Start episode [videoId] with its best release, from where the viewer stopped in it. */
    fun onPlayEpisode(videoId: String)

    /** Start the release of the sources row [key]. */
    fun onChooseSource(key: String)

    /** Show the sources of [filter]. */
    fun onSourceFilter(filter: SourceFilter)

    /**
     * The sources are of video [videoId] (an episode's button, or a long press) from now on, so that [onChooseSource]
     * starts one of its releases; null when the sources sheet (the TV's panel) was closed: they are Play's again.
     */
    fun onSourcesOf(videoId: String?)

    /** Show the episodes of season [number]. */
    fun onSeason(number: Int)

    /** Do [action]: My List, or what "⋯" offers (the trailer leaves the app). */
    fun onAction(action: TitleAction)

    /** Ask the add-ons again: for the title when it failed, else for the releases. */
    fun onRetry()

    /** Leave the page. */
    fun onBack()
}
