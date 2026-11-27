package codes.afk.velvet.feature.player

import codes.afk.velvet.core.data.EpisodeRelease
import codes.afk.velvet.core.data.StartMarks
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.model.WatchProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The season's episodes while the episodes panel is open: each watched, in progress, unwatched or playing, following
 * what is saved. Choosing one plays it in the best release (the same one the series is in, when the add-ons offer it);
 * the next episode plays in the release up-next already found for it ([foundFor]), whose start is likely ready.
 */
@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: the list follows the panel, the season and what plays
internal class EpisodesModel(
    private val request: PlayerRequest,
    private val services: PlayerServices,
    private val session: PlayerSession,
    private val local: MutableStateFlow<Local>,
    private val scope: CoroutineScope,
    private val foundFor: (String) -> EpisodeRelease?,
) {
    /** The season the viewer switched to; null follows the season of what plays. */
    private val chosenSeason = MutableStateFlow<Int?>(null)

    /** Fills [Local.episodes] while the panel is open, and clears it when it closes. */
    suspend fun run() {
        combine(
                local.map { it.panel == PlayerPanel.Episodes }.distinctUntilChanged(),
                chosenSeason,
                session.playing,
            ) { open, season, playing ->
                Triple(open, season, playing?.videoId)
            }
            .flatMapLatest { (open, season, playingId) ->
                if (open && playingId != null) listFor(playingId, season) else flowOf(null)
            }
            .collect { episodes -> local.update { it.copy(episodes = episodes) } }
    }

    private fun listFor(playingId: String, season: Int?): Flow<EpisodesUi?> = flow {
        val detail = session.detail() ?: return@flow emit(null)
        val shown = season ?: detail.videos.firstOrNull { it.id == playingId }?.season ?: return@flow emit(null)
        val ids = detail.videos.filter { it.season == shown }.map { it.id }
        val saved: Flow<Map<String, WatchProgress>> =
            if (ids.isEmpty()) flowOf(emptyMap())
            else
                combine(ids.map { id -> services.progress.progress(id) }) {
                    it.filterNotNull().associateBy { p -> p.videoId }
                }
        saved.collect { emit(episodesUi(detail.videos, shown, playingId, it, detail.runtime)) }
    }

    fun selectSeason(season: Int) {
        chosenSeason.value = season
    }

    /** Plays [videoId] in the best release; the panel closes once it starts. Nothing happens when nothing plays it. */
    fun play(videoId: String) {
        val tapped = services.time.markNow()
        scope.launch {
            val current = session.playing.value ?: return@launch
            if (videoId == current.videoId) return@launch close()
            val found =
                foundFor(videoId)
                    ?: services.releases.forEpisode(request.type, videoId, current.choice.bingeGroup)
                    ?: return@launch
            val playback = services.preferences.preferences.first().playback
            val marks = StartMarks(tapped, services.time.markNow())
            session.begin(
                found.release.toChosen(videoId, current.choice.title, playback, marks),
                videoId,
                StartAt.Prompt,
            )
            chosenSeason.value = null
        }
    }

    private fun close() = local.update { it.copy(panel = PlayerPanel.None) }
}
