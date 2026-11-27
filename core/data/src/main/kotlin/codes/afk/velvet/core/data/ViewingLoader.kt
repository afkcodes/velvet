package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Viewing
import codes.afk.velvet.core.addons.runtimeOf
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import javax.inject.Inject
import kotlin.time.Duration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * What ranking a video's releases weighs besides the releases and the device (`rankReleases`): the viewer's preferred
 * quality and audio languages, the connection's usual speed and the video's runtime. Every place that ranks reads it
 * here, so Play, the sources list and the player's next best agree.
 */
public class ViewingLoader
@Inject
constructor(
    private val preferences: PreferencesRepository,
    private val speeds: ConnectionSpeedRepository,
    private val meta: MetaRepository,
    private val choices: PlayerChoicesRepository,
) {
    /**
     * The viewing of [videoId] (a movie id, or an episode id such as `tt0903747:1:1`), following the viewer's choices
     * and the connection. The runtime is the title's, read once from its meta (cached for any title on screen): a
     * movie's own, a series' typical episode's, as the add-ons give no episode one of its own.
     *
     * The audio language is the one the viewer last picked by hand in the title (a show watched in Hindi), else
     * Settings'. It stands alone: ranking asks whether a release lacks every language it is given, so Settings' beside
     * it would let a release in those count as well. When it isn't Settings' own it is also the title's language
     * ([Viewing.titleLanguage]), whose releases Play puts first.
     */
    public fun viewing(type: ContentType, videoId: String): Flow<Viewing> =
        combine(
            preferences.preferences.map { it.playback }.distinctUntilChanged(),
            choices.choices.map { it.titles[titleIdOf(videoId)]?.audioLanguage }.distinctUntilChanged(),
            speeds.current.map { it?.bitsPerSecond }.distinctUntilChanged(),
            flow { emit(runtime(type, videoId)) },
        ) { playback, picked, speed, runtime ->
            val settings = playback.audioLanguageCodes()
            Viewing(
                quality = playback.quality,
                audioLanguages = picked?.let(::spellingsOf) ?: settings,
                speedBps = speed,
                runtime = runtime,
                titleLanguage = picked?.takeIf { it !in settings },
            )
        }

    private suspend fun runtime(type: ContentType, videoId: String): Duration? =
        (meta.meta(type, titleIdOf(videoId)).first() as? Outcome.Success)?.value?.runtime?.let(::runtimeOf)
}
