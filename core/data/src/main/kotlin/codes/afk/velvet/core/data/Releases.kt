package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.PlayingRelease
import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.lighterRelease
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.StreamSource
import java.util.Locale
import java.util.MissingResourceException
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** How long the add-ons are given to name the releases of a video when the player looks for another one. */
private val RELEASE_WAIT = 15.seconds

/** A release for an episode, and whether it is the one the series was already watched in ([sameRelease]). */
public data class EpisodeRelease(val release: Release, val sameRelease: Boolean)

/**
 * Finds the releases of a video again, mid-playback: another one when a release fails, the one an episode follows on
 * with, and a lighter one when the connection can't keep up. Asks every add-on (the same fan-out as the stream list)
 * and ranks what comes back with `rankReleases`, the order Play and the sources list use: the first is what Play
 * starts, the one after it is the next best. Ranking and choosing run off the main thread.
 */
public class ReleaseFinder
@Inject
constructor(
    private val streams: StreamRepository,
    private val viewings: ViewingLoader,
    private val device: PlaybackCapabilities,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) {
    /** The playable releases of [videoId], best first; empty when nobody answered in time. */
    public suspend fun ranked(type: ContentType, videoId: String): List<Release> {
        val latest = answers(type, videoId) ?: return emptyList()
        val viewing = viewings.viewing(type, videoId).first()
        return withContext(defaultDispatcher) { latest.ranked(viewing, device) }
    }

    /**
     * The release to step down to from [playing] (see `lighterRelease`) when the connection, measured now at
     * [speedBps], can't keep up with it: the add-ons are asked for [videoId] again, and the release chosen keeps the
     * language [heard] (a track's ISO 639-2 code such as `eng`; null: the viewer's preferred audio languages). Null
     * when none is lighter, or nobody answered in time.
     */
    public suspend fun lighterThan(
        type: ContentType,
        videoId: String,
        playing: PlayingRelease,
        speedBps: Long,
        heard: String?,
    ): Release? {
        val latest = answers(type, videoId) ?: return null
        val usual = viewings.viewing(type, videoId).first()
        val viewing =
            usual.copy(speedBps = speedBps, audioLanguages = heard?.let(::spellingsOf) ?: usual.audioLanguages)
        return withContext(defaultDispatcher) {
            lighterRelease(playing, latest.sources.answered, latest.details.described, viewing, device)
        }
    }

    /** What the add-ons answered for [videoId], as far as they had within [RELEASE_WAIT]; null when nobody had. */
    private suspend fun answers(type: ContentType, videoId: String): StreamResults? {
        var latest: StreamResults? = null
        withTimeoutOrNull(RELEASE_WAIT) { streams.streams(type, videoId).collect { latest = it } }
        return latest
    }

    /** The best release of [videoId] other than the one at [failed]; null when there is none. */
    public suspend fun alternativeTo(type: ContentType, videoId: String, failed: StreamSource): Release? =
        ranked(type, videoId).firstOrNull { it.stream.source != failed }

    /** The release [failed] again with a fresh link, when the add-ons still offer it (see [sameReleaseAs]). */
    public suspend fun again(type: ContentType, videoId: String, failed: ChosenStream): Release? =
        ranked(type, videoId).sameReleaseAs(failed)

    /**
     * The release [videoId] follows on with: the first ranked one of the same [bingeGroup] when the add-ons offer it,
     * else the first ranked. Null when no release can be played.
     */
    public suspend fun forEpisode(type: ContentType, videoId: String, bingeGroup: String?): EpisodeRelease? {
        val releases = ranked(type, videoId)
        val same = bingeGroup?.let { group -> releases.firstOrNull { it.stream.hints.bingeGroup == group } }
        return (same ?: releases.firstOrNull())?.let { EpisodeRelease(it, sameRelease = same != null) }
    }
}

/**
 * This release as the player is handed it: with the viewer's language choices, ready for [ChosenStreamHolder]; [marks]
 * say when the start was asked for and the release chosen.
 */
public fun Release.toChosen(
    videoId: String,
    title: String,
    playback: PlaybackPreferences,
    marks: StartMarks? = null,
): ChosenStream =
    ChosenStream(
        videoId = videoId,
        title = title,
        stream = stream,
        subtitles = stream.subtitles,
        preferredAudioLanguages = playback.audioLanguageCodes(),
        preferredSubtitleLanguages = playback.subtitleLanguageCodes(),
        release = this,
        marks = marks,
    )

/** A three-letter code's two-letter twin (`fra` to `fr`), for the languages the device knows. */
private val TwoLetterCodes: Map<String, String> by lazy {
    Locale.getISOLanguages()
        .mapNotNull { two ->
            try {
                Locale.forLanguageTag(two).isO3Language.takeIf { it.isNotEmpty() }?.let { it to two }
            } catch (_: MissingResourceException) {
                null
            }
        }
        .toMap()
}

/** A track's language ([code], ISO 639-2 such as `eng`) as releases and add-ons spell it: `eng` and `en`. */
private fun spellingsOf(code: String): List<String> = listOfNotNull(code, TwoLetterCodes[code]).distinct()
