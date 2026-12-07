package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PlaybackFit
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream

// Stepping down mid-film: when the connection can't keep up with the release playing, the player moves to a lighter
// release of the same video at the same second. Which one is chosen here, by S1's fit rules (ConnectionOrder.kt).

/**
 * Whether this release is below 720p: the player never steps down to it without asking, whatever the viewer's setting.
 * An unsaid height is never stepped down to (see [lighterRelease]).
 */
public val Release.isBelowHd: Boolean
    get() = (quality.resolution?.height ?: 0) < Resolution.Hd.height

/**
 * The release to step down to from [playing] when the connection can't keep up with it, among the releases of the same
 * video the add-ons now offer ([answers], with AIOStreams' Search API [details]); null when none is lighter. The
 * [viewing]'s speed is the one measured now (null: nothing is chosen), and its audio languages are those of the sound
 * heard now (`eng` and `en`; none: any).
 *
 * A candidate must be lighter by at least one of S1's steps ([OVERSHOOT_STEP]: a known bitrate at most 85 % of what
 * [playing] needs; one barely lighter costs a re-buffer and stalls the same), never a step up (a stated height at most
 * the playing one's), in the language heard (a release that names none counts as in it), ready or not known to need a
 * download (one a service must fetch first may take minutes, or never start; so neither is one whose readiness nothing
 * says from an add-on that plays through a debrid service: it may be such a one, and a stall beats a switch to a
 * release that doesn't start), playable here, not stated too small to be the video ([isTooSmallFor]: it would be the
 * lightest of all), and not one the caller [leaves out][without] (a placeholder seen). Among them S1's fit rules
 * choose, kept around the release playing as they are kept around a run's first ([FitOrder]): the fitting ones first,
 * those that keep most of what this screen shows of it before the rest, then, when none fits, the nearest by S1's
 * nearness. So a 4K TV keeps 4K and Dolby Vision when a lighter 4K fits, and a phone keeps what its screen shows.
 * Whether to ask first is the caller's: below 720p it always asks ([isBelowHd]). The streams' words are read by
 * [reader] (see [StreamReader]). Traced as `releases.stepDown` with the number of streams.
 */
public fun lighterRelease(
    playing: PlayingRelease,
    answers: List<AddonResponse<List<Stream>>>,
    details: List<SearchResult>,
    viewing: Viewing,
    device: PlaybackCapabilities,
    without: (Release) -> Boolean = { false },
    reader: StreamReader = StreamReader(),
): Release? {
    val speed = viewing.speedBps ?: return null
    return traced({ "releases.stepDown n=${answers.streamCount}" }) {
        val height = playing.release.quality.resolution?.height
        val candidates =
            answers
                .flatMap { releasesOf(it, details, device, viewing, reader) }
                .filter { it.canReplace(playing.bitrateBps, height, viewing.audioLanguages) && !without(it.release) }
                .map { Ranked(it, distanceFrom(viewing.quality, it.height)) }
                .sortedWith(compareBy({ it.described.availability.rank }, { it.distance }))
        val kept = described(playing.release, details, device, reader)
        val distance = distanceFrom(viewing.quality, kept.height)
        FitOrder(speed, viewing, device).around(Ranked(kept, distance), candidates).firstOrNull()?.described?.release
    }
}

/**
 * The release playing, described as ranking describes the add-ons' (its details are AIOStreams' only); it plays, so it
 * needs no download.
 */
private fun described(
    release: Release,
    details: List<SearchResult>,
    device: PlaybackCapabilities,
    reader: StreamReader,
): Described {
    val reading = reader.readingOf(release.stream, if (release.addon.isAiostreams) details else emptyList())
    return Described(release, reading, fitOf(reading.traits, device), mayNeedDownload = false)
}

/**
 * Whether this release can take the place of one that needs [needBps] and is [height] lines tall (null: unsaid) for a
 * viewer hearing [languages]: see [lighterRelease].
 */
private fun Described.canReplace(needBps: Long, height: Int?, languages: List<String>): Boolean {
    val bitrate = release.bitrateBps
    val own = release.quality.resolution?.height
    return bitrate != null &&
        bitrate <= needBps * (1 - OVERSHOOT_STEP) &&
        own != null &&
        (height == null || own <= height) &&
        availability.cached != false &&
        !mayNeedDownload &&
        !tooSmall &&
        fit != PlaybackFit.WontPlay &&
        !reading.spoken.lacks(languages)
}
