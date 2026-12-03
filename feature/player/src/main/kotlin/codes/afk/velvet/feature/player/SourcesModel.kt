package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.OfferedReleases
import codes.afk.velvet.core.data.SeenPlaceholders
import codes.afk.velvet.core.data.StartMarks
import codes.afk.velvet.core.data.sameReleaseAs
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.ui.sources.SourceClip
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.core.ui.sources.SourceMarks
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.core.ui.sources.key
import codes.afk.velvet.core.ui.sources.sourcesContentOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The releases the panel lists for [videoId]; nothing is [offered] until the first add-on answers. */
private class Listed(val videoId: String, val offered: OfferedReleases?)

/**
 * The releases of what plays, while the Sources panel is open, and the way to another of them. The add-ons are asked
 * each time it opens, and the list keeps the ranking's order ([OfferedReleases.ranked]). It never moves under a finger:
 * a list already known for the video stays until all have answered again, and one the viewer has touched stays as it is
 * until the panel opens again. A release chosen plays at the same second ([SameSecond]). The links stay in here.
 */
@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: what is listed is followed only while the panel is open
internal class SourcesModel(
    private val request: PlayerRequest,
    private val services: PlayerServices,
    private val session: PlayerSession,
    private val sameSecond: SameSecond,
    private val local: MutableStateFlow<Local>,
    private val scope: CoroutineScope,
) : SourcesActions {
    private val listed = MutableStateFlow<Listed?>(null)
    private val filter = MutableStateFlow<SourceFilter>(SourceFilter.All)
    private val attempt = MutableStateFlow(0)

    /** The viewer has their finger, or the remote, on the list. */
    private var touched = false
    private var switching: Job? = null

    /** The video whose sources are shown: what plays, while the panel is open. */
    private val shownFor: Flow<String?> =
        combine(local.map { it.panel == PlayerPanel.Sources }.distinctUntilChanged(), session.playing) { open, playing
                ->
                playing?.videoId?.takeIf { open }
            }
            .distinctUntilChanged()

    suspend fun run(): Unit = coroutineScope {
        launch { combine(shownFor, attempt) { videoId, _ -> videoId }.collectLatest { it?.let { id -> ask(id) } } }
        shownFor
            .flatMapLatest { videoId -> if (videoId == null) flowOf(null) else contentsOf(videoId) }
            .collect { content -> local.update { it.copy(sources = content) } }
    }

    private suspend fun ask(videoId: String) {
        touched = false
        // A list opens on All, as the title page's does.
        filter.value = SourceFilter.All
        val known = listed.value?.takeIf { it.videoId == videoId }?.offered?.takeIf { it.ranked.isNotEmpty() }
        if (known == null) listed.value = Listed(videoId, null)
        val offers = services.releases.offered(request.type, videoId)
        if (known == null) offers.collect { show(videoId, it) }
        else offers.lastOrNull()?.takeIf { it.ranked.isNotEmpty() }?.let { show(videoId, it) }
    }

    private fun show(videoId: String, offered: OfferedReleases) {
        if (!touched) listed.value = Listed(videoId, offered)
    }

    private fun contentsOf(videoId: String): Flow<SourcesContent> =
        combine(listed, filter, session.playing, services.placeholders.of(videoId)) { listed, filter, playing, seen ->
            val offered = listed?.takeIf { it.videoId == videoId }?.offered
            val releases = offered?.ranked.orEmpty()
            val marks =
                SourceMarks(
                    playing = playing?.let { releases.playing(it.choice) }?.key,
                    speedBps = offered?.speedBps,
                    clipOf = { release -> clipOf(release, seen) },
                )
            sourcesContentOf(offered?.results?.sources, releases, filter, marks)
        }

    private fun clipOf(release: Release, seen: SeenPlaceholders): SourceClip? =
        seen.clipOf(release)?.let {
            SourceClip(episode = request.type == ContentType.Series, timeLabel(it.inWholeMilliseconds))
        }

    override fun onSourceFilter(filter: SourceFilter) {
        this.filter.value = filter
    }

    override fun onSourcesTouched() {
        touched = listed.value?.offered?.ranked.orEmpty().isNotEmpty()
    }

    override fun onAskSourcesAgain() {
        attempt.update { it + 1 }
    }

    /** Plays the release of the row [key]; the one playing is not among them by its key, and only closes the panel. */
    override fun onChooseSource(key: String) {
        val release = listed.value?.offered?.ranked?.firstOrNull { it.key == key } ?: return close()
        if (switching?.isActive == true) return
        switching = scope.launch {
            play(release)
            // After the switch, so a failure the panel stood over doesn't show again for the moment it takes.
            close()
        }
    }

    private suspend fun play(release: Release) {
        val playing = session.playing.value ?: return
        if (playing.placeholder) {
            // The second a clip is at is not the film's: the release starts where the viewer wanted the film.
            val playback = services.preferences.preferences.first().playback
            val asked = StartMarks.at(services.time.markNow())
            val choice = release.toChosen(playing.videoId, playing.choice.title, playback, asked, byHand = true)
            session.begin(choice, playing.videoId, session.wanted)
        } else {
            sameSecond.mark()
            local.update(Local::forAnotherRelease)
            sameSecond.swap(release, SwapReason.ByHand)
        }
    }

    private fun close() = local.update { it.closed().copy(interactions = it.interactions + 1) }
}

/** The one of these that is [choice], by its link or, as add-ons give new links for the same file, by what it is. */
private fun List<Release>.playing(choice: ChosenStream): Release? =
    firstOrNull { it.stream.source == choice.stream.source } ?: sameReleaseAs(choice)
