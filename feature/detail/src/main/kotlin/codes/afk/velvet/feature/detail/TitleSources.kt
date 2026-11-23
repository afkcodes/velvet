package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.summarizeQuality
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.data.StreamRepository
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.data.SubtitleRepository
import codes.afk.velvet.core.data.audioLanguageCodes
import codes.afk.velvet.core.data.described
import codes.afk.velvet.core.data.ranked
import codes.afk.velvet.core.data.subtitleLanguageCodes
import codes.afk.velvet.core.model.ContentType
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * Where a video of the page can be watched: its releases from every add-on, ranked for the viewer's preferred quality,
 * and the hand-over of the chosen one to the player. A release's link stays in here and in the holder; nothing of it
 * goes into the page's state.
 */
internal class TitleSources
@Inject
constructor(
    private val streams: StreamRepository,
    private val subtitles: SubtitleRepository,
    private val preferences: PreferencesRepository,
    private val chosen: ChosenStreamHolder,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * The releases of [videoId] as the add-ons answer, best first (`StreamResults.ranked`), ranked again when the
     * preferred quality changes. Reading the releases' text and ranking them runs off the main thread.
     */
    fun of(type: ContentType, videoId: String): Flow<VideoSources> {
        val results = streams.streams(type, videoId).onStart<StreamResults?> { emit(null) }
        val quality = preferences.preferences.map { it.playback.quality }.distinctUntilChanged()
        val captions = flow {
            emit(false)
            emit(hasCaptions(type, videoId))
        }
        return combine(results, quality, captions) { answered, preferred, subtitled ->
                VideoSources(
                    videoId = videoId,
                    results = answered,
                    releases = answered?.ranked(preferred).orEmpty(),
                    summary =
                        answered?.let {
                            summarizeQuality(it.sources.answered, it.details.described, subtitled)
                        },
                )
            }
            .flowOn(defaultDispatcher)
    }

    /**
     * Hands [release] of [videoId] (of the title called [title]) to the player, with the subtitles the add-on offered
     * with it and the viewer's languages. Call it right before opening the player.
     */
    suspend fun choose(videoId: String, title: String, release: Release) {
        val playback = preferences.preferences.first().playback
        chosen.set(
            ChosenStream(
                videoId = videoId,
                title = title,
                stream = release.stream,
                subtitles = release.stream.subtitles,
                preferredAudioLanguages = playback.audioLanguageCodes(),
                preferredSubtitleLanguages = playback.subtitleLanguageCodes(),
                release = release,
            )
        )
    }

    private suspend fun hasCaptions(type: ContentType, videoId: String): Boolean =
        (subtitles.subtitles(type, videoId) as? Outcome.Success)?.value.orEmpty().values.any { it.isNotEmpty() }
}
