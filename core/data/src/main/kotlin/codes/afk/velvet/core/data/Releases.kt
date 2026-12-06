package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.PlayingRelease
import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.lighterRelease
import codes.afk.velvet.core.addons.opensWithoutFetching
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.StreamSource
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** How long the add-ons are given to name the releases of a video when the player looks for another one. */
private val RELEASE_WAIT = 15.seconds

/** A release for an episode, and whether it is the one the series was already watched in ([sameRelease]). */
public data class EpisodeRelease(val release: Release, val sameRelease: Boolean)

/**
 * The releases of a video offered so far: what the add-ons answered ([results]), the playable ones best first
 * ([ranked]), and the connection's usual speed they were ranked for ([speedBps], null while it is unknown).
 */
public class OfferedReleases(
    public val results: StreamResults,
    public val ranked: List<Release>,
    public val speedBps: Long?,
)

/**
 * Finds the releases of a video again, mid-playback: another one when a release fails, the one an episode follows on
 * with, a lighter one when the connection can't keep up, and all of them for the player's own list. Asks every add-on
 * (the same fan-out as the stream list) and ranks what comes back with `rankReleases`, the order Play and the sources
 * list use: the first is what Play starts, the one after it is the next best. What it chooses by itself is never a
 * placeholder seen ([Placeholders]) while there is another. Ranking and choosing run off the main thread.
 */
public class ReleaseFinder
@Inject
constructor(
    private val streams: StreamRepository,
    private val viewings: ViewingLoader,
    private val device: PlaybackCapabilities,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    private val placeholders: Placeholders,
) {
    /** The playable releases of [videoId], best first; empty when nobody answered in time. */
    public suspend fun ranked(type: ContentType, videoId: String): List<Release> {
        val latest = answers(type, videoId) ?: return emptyList()
        val viewing = viewings.viewing(type, videoId).first()
        return withContext(defaultDispatcher) { latest.ranked(viewing, device) }
    }

    /**
     * The playable releases of [videoId] as the add-ons answer, best first; completes when all have. They are ranked
     * for the viewer's choices and the connection as they are when asked: a list the viewer reads keeps its order.
     */
    public fun offered(type: ContentType, videoId: String): Flow<OfferedReleases> = flow {
        val viewing = viewings.viewing(type, videoId).first()
        emitAll(
            streams.streams(type, videoId).map {
                OfferedReleases(it, it.ranked(viewing, device), viewing.speedBps)
            }
        )
    }
        .flowOn(defaultDispatcher)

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
        val seen = placeholders.seen(videoId)
        return withContext(defaultDispatcher) {
            lighterRelease(
                playing,
                latest.sources.answered,
                latest.details.described,
                viewing,
                device,
                without = { it in seen },
                reader = latest.reader,
            )
        }
    }

    /** What the add-ons answered for [videoId], as far as they had within [RELEASE_WAIT]; null when nobody had. */
    private suspend fun answers(type: ContentType, videoId: String): StreamResults? {
        var latest: StreamResults? = null
        withTimeoutOrNull(RELEASE_WAIT) { streams.streams(type, videoId).collect { latest = it } }
        return latest
    }

    /** The best release of [videoId] other than the one at [failed] and the placeholders seen; null when none is. */
    public suspend fun alternativeTo(type: ContentType, videoId: String, failed: StreamSource): Release? {
        val ranked = ranked(type, videoId)
        val seen = placeholders.seen(videoId)
        return ranked.firstOrNull { it.stream.source != failed && it !in seen }
    }

    /**
     * The release to open by itself after those at [tried] turned out to be placeholders: the best other one of
     * [videoId] that is not one seen and whose opening makes no service fetch anything. Null when there is none.
     */
    public suspend fun afterPlaceholders(type: ContentType, videoId: String, tried: List<StreamSource>): Release? {
        val ranked = ranked(type, videoId)
        val seen = placeholders.seen(videoId)
        return ranked.firstOrNull { it.stream.source !in tried && it !in seen && it.opensWithoutFetching }
    }

    /** The release [failed] again with a fresh link, when the add-ons still offer it (see [sameReleaseAs]). */
    public suspend fun again(type: ContentType, videoId: String, failed: ChosenStream): Release? =
        ranked(type, videoId).sameReleaseAs(failed)

    /**
     * The release [videoId] follows on with: the first ranked one of the same [bingeGroup] when the add-ons offer it,
     * else the first ranked, passing over the placeholders seen of it as Play does ([forPlay]). Null when no release
     * can be played.
     */
    public suspend fun forEpisode(type: ContentType, videoId: String, bingeGroup: String?): EpisodeRelease? {
        val releases = ranked(type, videoId).forPlay(placeholders.seen(videoId))
        val same = bingeGroup?.let { group -> releases.firstOrNull { it.stream.hints.bingeGroup == group } }
        return (same ?: releases.firstOrNull())?.let { EpisodeRelease(it, sameRelease = same != null) }
    }
}

/**
 * This release as the player is handed it: with the viewer's language choices, ready for [ChosenStreamHolder]; [marks]
 * say when the start was asked for and the release chosen, [byHand] that the viewer chose it from the sources.
 */
public fun Release.toChosen(
    videoId: String,
    title: String,
    playback: PlaybackPreferences,
    marks: StartMarks? = null,
    byHand: Boolean = false,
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
        byHand = byHand,
    )
