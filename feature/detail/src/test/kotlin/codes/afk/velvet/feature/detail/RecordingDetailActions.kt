package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.sources.SourceFilter

/** Records what a screen asked for, in order, as short words a test can compare. */
internal class RecordingDetailActions : DetailActions {
    val calls = mutableListOf<String>()

    /** What the page does when an episode's sources are asked for: a test sets the state that answers it. */
    var onEpisodeSourcesAsked: (String) -> Unit = {}

    override fun onPlay() {
        calls += "play"
    }

    override fun onPlayEpisode(videoId: String) {
        calls += "episode $videoId"
    }

    override fun onChooseSource(key: String) {
        calls += "source $key"
    }

    override fun onSourceFilter(filter: SourceFilter) {
        calls += "filter $filter"
    }

    override fun onSourcesOf(videoId: String?) {
        calls += if (videoId == null) "sources closed" else "episode sources $videoId"
        if (videoId != null) onEpisodeSourcesAsked(videoId)
    }

    override fun onSeason(number: Int) {
        calls += "season $number"
    }

    override fun onAction(action: TitleAction) {
        calls += "action $action"
    }

    override fun onOpenTitle(title: MetaPreview) {
        calls += "title ${title.id}"
    }

    override fun onSeeAll(target: SeeAllTarget) {
        calls += "see all ${target.genre}"
    }

    override fun onOpenPerson(person: CastMember) {
        calls += "person ${person.personId}"
    }

    override fun onRetry() {
        calls += "retry"
    }

    override fun onBack() {
        calls += "back"
    }
}
