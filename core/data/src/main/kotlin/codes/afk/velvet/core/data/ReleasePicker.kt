package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.model.ContentType
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * How every Play button picks what to play, so the viewer never has to choose: the releases of the video, ranked for
 * their preferred quality ([StreamResults.ranked], `rankReleases`), and the first of them, handed to the player. A
 * title's page shows the same ranked list as its sources, so what it marks "Play picks this" is what Play starts.
 */
public class ReleasePicker
@Inject
constructor(
    private val streams: StreamRepository,
    private val preferences: PreferencesRepository,
    private val chosen: ChosenStreamHolder,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * The release Play starts for [videoId] (a movie id, or an episode id such as `tt0903747:1:1`): the first ranked
     * one as soon as any has arrived, not waiting for slower add-ons. Null once every add-on has answered without one
     * the player can open. Reading and ranking the releases runs off the main thread.
     */
    public suspend fun best(type: ContentType, videoId: String): Release? {
        val quality = preferences.preferences.first().playback.quality
        return streams
            .streams(type, videoId)
            .map { results -> results.ranked(quality) to results.sources.isComplete }
            .flowOn(defaultDispatcher)
            .firstOrNull { (ranked, complete) -> ranked.isNotEmpty() || complete }
            ?.first
            ?.firstOrNull()
    }

    /**
     * Hands [release] of [videoId] (of the title called [title]) to the player, with the subtitles the add-on offered
     * with it and the viewer's languages. Call it right before opening the player.
     */
    public suspend fun hand(videoId: String, title: String, release: Release) {
        val playback = preferences.preferences.first().playback
        chosen.set(
            ChosenStream(
                videoId = videoId,
                title = title,
                stream = release.stream,
                subtitles = release.stream.subtitles,
                preferredAudioLanguages = playback.audioLanguageCodes(),
                preferredSubtitleLanguages = playback.subtitleLanguageCodes(),
            )
        )
    }

    /**
     * Picks the best release of [videoId] and hands it to the player: true when there was one, so the player can open.
     */
    public suspend fun start(type: ContentType, videoId: String, title: String): Boolean {
        val release = best(type, videoId) ?: return false
        hand(videoId, title, release)
        return true
    }
}
