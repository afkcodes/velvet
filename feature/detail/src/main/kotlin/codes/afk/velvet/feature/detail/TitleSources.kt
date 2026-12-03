package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.summarizeQuality
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.Placeholders
import codes.afk.velvet.core.data.PlayerChoicesRepository
import codes.afk.velvet.core.data.QualityRepository
import codes.afk.velvet.core.data.ReleasePicker
import codes.afk.velvet.core.data.ResumeMatch
import codes.afk.velvet.core.data.StreamRepository
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.data.SubtitleRepository
import codes.afk.velvet.core.data.ViewingLoader
import codes.afk.velvet.core.data.described
import codes.afk.velvet.core.data.ranked
import codes.afk.velvet.core.data.resumeMatchOf
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PlayedRelease
import codes.afk.velvet.core.ui.qualityBadges
import javax.inject.Inject
import kotlin.time.ComparableTimeMark
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * Where a video of the page can be watched: its releases from every add-on, ranked for the viewer's preferred quality
 * and the connection, and the hand-over of the chosen one to the player. A release's link stays in here and in the
 * holder; nothing of it goes into the page's state.
 */
internal class TitleSources
@Inject
constructor(
    private val streams: StreamRepository,
    private val subtitles: SubtitleRepository,
    private val viewings: ViewingLoader,
    private val picker: ReleasePicker,
    private val quality: QualityRepository,
    private val device: PlaybackCapabilities,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    private val choices: PlayerChoicesRepository,
    private val placeholders: Placeholders,
) {
    /** What [knownToHaveNoBadges] first said for each video: the page's words are laid out once for it. */
    private val noBadges = HashMap<String, Boolean>()

    /**
     * Whether [videoId] is already known to carry no quality badges: an answer is kept for it (fresh or stale,
     * from #17's cache) and it has none. Nobody is asked: unknown is false, and the hero keeps a row for them. The
     * first answer for a video is the one kept, so an answer coming later never moves the page's words.
     */
    suspend fun knownToHaveNoBadges(type: ContentType, videoId: String): Boolean =
        noBadges[videoId]
            ?: (quality.known(type, videoId)?.let { qualityBadges(it).isEmpty() } == true).also {
                noBadges[videoId] = it
            }

    /**
     * The releases of [videoId] as the add-ons answer, best first (`StreamResults.ranked`), ranked again when the
     * viewer's choices or the connection change. Reading the releases' text and ranking them runs off the main thread.
     */
    fun of(type: ContentType, videoId: String): Flow<VideoSources> {
        val results = streams.streams(type, videoId).onStart<StreamResults?> { emit(null) }
        val captions = flow {
            emit(false)
            emit(hasCaptions(type, videoId))
        }
        val viewing = viewings.viewing(type, videoId)
        return combine(results, viewing, captions, placeholders.of(videoId)) { answered, viewing, subtitled, seen ->
                VideoSources(
                    videoId = videoId,
                    results = answered,
                    releases = answered?.ranked(viewing, device).orEmpty(),
                    summary =
                        answered?.let {
                            summarizeQuality(it.sources.answered, it.details.described, subtitled, device)
                        },
                    speedBps = viewing.speedBps,
                    placeholders = seen,
                )
            }
            .flowOn(defaultDispatcher)
    }

    /**
     * Hands [release] of [videoId] (of the title called [title]) to the player, with the subtitles the add-on offered
     * with it and the viewer's languages; the viewer asked for it at [tapped], and chose it from the sources when
     * [byHand]. Call it right before opening the player.
     */
    suspend fun choose(
        type: ContentType,
        videoId: String,
        title: String,
        release: Release,
        tapped: ComparableTimeMark,
        byHand: Boolean,
    ) {
        picker.hand(type, videoId, title, release, tapped, byHand)
    }

    /** Now, as when the viewer asked for a start: its timeline runs from here. */
    fun tapped(): ComparableTimeMark = picker.markTap()

    /** The release each video last played on, by video id ([PlayedRelease]): what a Resume plays again. */
    fun playedReleases(): Flow<Map<String, PlayedRelease>> = choices.choices.map { it.releases }.distinctUntilChanged()

    /**
     * What [found] says of the release a Resume of [target] plays again (see [resumeMatchOf]): the one its video last
     * played on, from [memory], when the Play button says Resume and [found] are that video's sources; for any other
     * start, nothing ([NoResume]).
     */
    fun resumeOf(found: VideoSources?, target: PlayTarget?, memory: Map<String, PlayedRelease>): ResumeMatch {
        val resumed = target?.takeIf { it.resumes && it.videoId == found?.videoId }
        return if (found == null || resumed == null) NoResume
        else resumeMatchOf(memory[resumed.videoId], found.results, found.releases, device, found.placeholders)
    }

    private suspend fun hasCaptions(type: ContentType, videoId: String): Boolean =
        (subtitles.subtitles(type, videoId) as? Outcome.Success)?.value.orEmpty().values.any { it.isNotEmpty() }
}
