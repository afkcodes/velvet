package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.detailsOf
import codes.afk.velvet.core.addons.resolutionOf
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** How long the add-ons are given to name the releases of a video when the player looks for another one. */
private val RELEASE_WAIT = 15.seconds

/** Which add-on a release came from, and what AIOStreams' Search API said about it when it answered. */
public data class ReleaseOrigin(val addonName: String, val details: SearchResult? = null)

/** A release the player can open: the add-on's stream with where it came from. Its link prints nothing. */
public data class Release(val stream: Stream, val origin: ReleaseOrigin) {
    /** What ties releases of one source and encode together across episodes, so a series keeps its release. */
    val bingeGroup: String?
        get() = stream.hints.bingeGroup ?: origin.details?.bingeGroup
}

/**
 * Puts releases in the order the viewer would choose them: the best first. The one place that order is decided; the
 * player takes the first release that is not the one that just failed.
 */
public fun interface ReleaseRanking {
    /** [releases] best first, for a viewer with these [playback] choices. */
    public fun rank(releases: List<Release>, playback: PlaybackPreferences): List<Release>
}

/**
 * The ranking until the shared one of the title page lands (docs/specs/player.md: one "best release" order for the
 * title page and the player): the add-ons' own order, AIOStreams first, with the viewer's preferred quality moved to
 * the front: that height, then the nearest lower ones, then higher ones, then those that do not say.
 */
internal class AddonOrderRanking @Inject constructor() : ReleaseRanking {
    override fun rank(releases: List<Release>, playback: PlaybackPreferences): List<Release> {
        val wanted = playback.quality.resolution?.height ?: return releases
        return releases.sortedBy { release ->
            val height = resolutionOf(release.stream, release.origin.details)?.height
            when {
                height == null -> Int.MAX_VALUE
                height == wanted -> 0
                height < wanted -> wanted - height
                else -> wanted + height
            }
        }
    }
}

private val PreferredQuality.resolution: Resolution?
    get() =
        when (this) {
            PreferredQuality.Best -> null
            PreferredQuality.Uhd -> Resolution.Uhd
            PreferredQuality.FullHd -> Resolution.FullHd
            PreferredQuality.Hd -> Resolution.Hd
        }

/** A release for an episode, and whether it is the one the series was already watched in ([sameRelease]). */
public data class EpisodeRelease(val release: Release, val sameRelease: Boolean)

/**
 * Finds the releases of a video again, mid-playback: another one when a release fails, and the one an episode follows
 * on with. Asks every add-on (the same fan-out as the stream list) and ranks what comes back with [ReleaseRanking].
 */
public class ReleaseFinder
@Inject
constructor(
    private val streams: StreamRepository,
    private val ranking: ReleaseRanking,
    private val preferences: PreferencesRepository,
) {
    /** The playable releases of [videoId], best first; empty when nobody answered in time. */
    public suspend fun ranked(type: ContentType, videoId: String): List<Release> {
        var latest: StreamResults? = null
        withTimeoutOrNull(RELEASE_WAIT) { streams.streams(type, videoId).collect { latest = it } }
        val results = latest ?: return emptyList()
        val details = (results.details as? SearchDetails.Loaded)?.results.orEmpty()
        val releases = results.sources.answered.flatMap { releasesOf(it, details) }
        return ranking.rank(releases, preferences.preferences.first().playback)
    }

    /** The best release of [videoId] other than the one at [failed]; null when there is none. */
    public suspend fun alternativeTo(type: ContentType, videoId: String, failed: StreamSource): Release? =
        ranked(type, videoId).firstOrNull { it.stream.source != failed }

    /**
     * The release [videoId] follows on with: the one of the same [bingeGroup] when the add-ons offer it, else the best.
     * Null when no release can be played.
     */
    public suspend fun forEpisode(type: ContentType, videoId: String, bingeGroup: String?): EpisodeRelease? {
        val releases = ranked(type, videoId)
        val same = bingeGroup?.let { group -> releases.firstOrNull { it.bingeGroup == group } }
        return (same ?: releases.firstOrNull())?.let { EpisodeRelease(it, sameRelease = same != null) }
    }

    private fun releasesOf(response: AddonResponse<List<Stream>>, details: List<SearchResult>): List<Release> {
        val known = if (response.addon.isAiostreams) details else emptyList()
        return (response.outcome as? Outcome.Success)
            ?.value
            .orEmpty()
            .filter { it.source is StreamSource.Url }
            .map { Release(it, ReleaseOrigin(response.addon.manifest.name, known.detailsOf(it))) }
    }
}

/** This release as the player is handed it: with the viewer's language choices, ready for [ChosenStreamHolder]. */
public fun Release.toChosen(videoId: String, title: String, playback: PlaybackPreferences): ChosenStream =
    ChosenStream(
        videoId = videoId,
        title = title,
        stream = stream,
        subtitles = stream.subtitles,
        preferredAudioLanguages = playback.audioLanguageCodes(),
        preferredSubtitleLanguages = playback.subtitleLanguageCodes(),
        origin = origin,
    )
