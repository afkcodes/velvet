package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PlaybackFit
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.ReleaseAvailability
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource

/**
 * One playable release of a video, with what is known about it. [stream] carries the link, which is a secret: a screen
 * shows the other fields, never the stream itself.
 */
public data class Release(
    val stream: Stream,
    /** The add-on that offered it. */
    val addon: Addon,
    /**
     * Its place in [addon]'s own answer; with the add-on's key it names the release for as long as the answer stands.
     */
    val position: Int,
    /** What it offers (see [qualityOf]). */
    val quality: QualitySummary,
    /** Whether it can start at once, and through which service (see [availabilityOf]). */
    val availability: ReleaseAvailability,
    /** Its file's size in bytes (see [sizeOf]). */
    val sizeBytes: Long?,
    /** Its name as its file is called (see [releaseNameOf]). */
    val name: String?,
)

/** Ready to play first, then those nothing is known about, then those a service must fetch first. */
private val ReleaseAvailability.rank: Int
    get() =
        when (cached) {
            true -> 0
            null -> 1
            false -> 2
        }

/**
 * The releases of one video best first. This is the one order of releases: Play starts the first by itself, a list of
 * sources shows the same list (so "Play picks this" is its first row by construction), and when a release fails the
 * next one is the next best. [answers] are the add-ons' answers in display order (AIOStreams first, then the user's
 * order, as [AddonClient.streamsFromAddons] emits them); [details] are AIOStreams' Search API results, which describe
 * only AIOStreams' own releases.
 *
 * Only links the player can open count. They are ordered by, in turn:
 * 1. whether they can start at once: ready to play, then unknown, then not cached (it may take minutes, or never);
 * 2. how well they play on [device]: as made, then reduced (Dolby Vision 7 as its HDR10 base layer, HDR on an SDR
 *    screen), then not at all (see [fitOf]). This only orders: when nothing plays, the first still is picked;
 * 3. the viewer's preferred quality (see [distanceFrom]; with [PreferredQuality.Best] this changes nothing);
 * 4. the add-ons' order, and within an add-on its own order, which for AIOStreams is the owner's configured sort.
 */
public fun rankReleases(
    answers: List<AddonResponse<List<Stream>>>,
    details: List<SearchResult>,
    quality: PreferredQuality,
    device: PlaybackCapabilities,
): List<Release> =
    answers
        .flatMap { response -> releasesOf(response, details, device) }
        .sortedWith(compareBy({ it.availability.rank }, { it.fit }, { distanceFrom(quality, it.stream, it.detail) }))
        .map { it.release }

/** A release and the Search API's details of it, which ranking needs once more. */
private class Described(val release: Release, val detail: SearchResult?, val fit: PlaybackFit) {
    val stream: Stream = release.stream
    val availability: ReleaseAvailability = release.availability
}

private fun releasesOf(
    response: AddonResponse<List<Stream>>,
    details: List<SearchResult>,
    device: PlaybackCapabilities,
): List<Described> {
    val known = if (response.addon.isAiostreams) details else emptyList()
    val streams = (response.outcome as? Outcome.Success)?.value.orEmpty()
    return streams.mapIndexedNotNull { position, stream ->
        if (stream.source !is StreamSource.Url) return@mapIndexedNotNull null
        val detail = known.detailsOf(stream)
        Described(releaseOf(response.addon, position, stream, detail), detail, fitOf(traitsOf(stream, detail), device))
    }
}

/** What is known of [stream], the [position]th of [addon]'s answer, with the Search API's [detail] of it if any. */
public fun releaseOf(addon: Addon, position: Int, stream: Stream, detail: SearchResult?): Release =
    Release(
        stream = stream,
        addon = addon,
        position = position,
        quality = qualityOf(stream, detail),
        availability = availabilityOf(stream, detail),
        sizeBytes = sizeOf(stream, detail),
        name = releaseNameOf(stream, detail),
    )
