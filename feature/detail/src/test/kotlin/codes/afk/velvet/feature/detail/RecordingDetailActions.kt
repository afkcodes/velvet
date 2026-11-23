package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.model.MetaPreview

/** Records what a screen asked for, in order, as short words a test can compare. */
internal class RecordingDetailActions : DetailActions {
    val calls = mutableListOf<String>()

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

    override fun onSourcesClosed() {
        calls += "sources closed"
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

    override fun onRetry() {
        calls += "retry"
    }

    override fun onBack() {
        calls += "back"
    }
}
