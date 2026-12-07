package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PlaybackFit
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.ReleaseAvailability
import codes.afk.velvet.core.model.ReleaseTraits
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource
import kotlin.time.Duration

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
    /**
     * What it needs of the connection, in bits per second: the Search API's bitrate, else its size over the video's
     * runtime ([bitrateOf]); null when neither is known.
     */
    val bitrateBps: Long? = null,
    /**
     * Nothing says whether it is ready, but [addon] plays through a debrid service that may fetch first (see
     * [Described.mayNeedDownload]): opening its link may make the service start downloading it.
     */
    val mayNeedDownload: Boolean = false,
)

/**
 * Whether opening this release's link makes no service fetch anything: it is known ready, or its add-on plays without a
 * debrid service that may fetch first. One not cached, or one [Release.mayNeedDownload] covers, is opened only when the
 * viewer plays it: resolving its link starts the service downloading the torrent.
 */
public val Release.opensWithoutFetching: Boolean
    get() = availability.cached != false && !mayNeedDownload

/**
 * The release playing and what it needs of the connection, in bits per second: its own bitrate when known, else what
 * the player measured of it while it played (see [lighterRelease]).
 */
public data class PlayingRelease(val release: Release, val bitrateBps: Long)

/** Ready to play first, then those nothing is known about, then those a service must fetch first. */
internal val ReleaseAvailability.rank: Int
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
 * only AIOStreams' own releases; [viewing] is what the viewer prefers and what the connection and the video allow.
 *
 * Only links the player can open count. They are ordered by, in turn:
 * 1. whether the size they state can be a video of that runtime at all (see [isTooSmallFor]): those that can't go last
 *    of all, whatever else they say;
 * 2. whether they can start at once: ready to play, then unknown, then not cached (it may take minutes, or never);
 * 3. whether they play here at all: those that can't ([PlaybackFit.WontPlay], see [fitOf]: no decoder for the codec or
 *    height, Dolby Vision 5 with no decoder) go behind those that can. This only orders: when nothing plays, the first
 *    still is picked;
 * 4. whether they state a size: those that state none go behind those that do;
 * 5. for a title the viewer watches in a language of their own picking ([Viewing.titleLanguage], a show watched in
 *    Hindi), whether the release names that language: those that do come first. A release that names none, and one that
 *    [may need a download][Described.mayNeedDownload] (only its add-on's order says whether it is ready), are never
 *    lifted;
 * 6. the viewer's preferred quality (see [distanceFrom]; with [PreferredQuality.Best] this changes nothing);
 * 7. the add-ons' order, and within an add-on its own order, which for AIOStreams is the owner's configured sort.
 *
 * Then, among releases equal in all of the above and of the same height (an unsaid height is a height of its own),
 * those that play reduced ([PlaybackFit.Reduced]: Dolby Vision 7 as its HDR10 base layer, HDR on an SDR screen) move
 * behind those that play as made, each keeping its order. A reduced release never moves behind one of another height,
 * so a 4K release that loses its Dolby Vision still comes before a 1080p one the add-ons listed after it.
 *
 * Last, once the connection's sustained speed is known ([Viewing.speedBps]), the order is fitted to it within each run
 * of releases equal in 1 to 4 (see [fittedTo]): those whose bitrate the connection carries (see [fitsConnection]; an
 * unknown bitrate fits) come first, and when the first release doesn't fit, the one that keeps most of what this screen
 * shows of it takes its place. Speed never lowers quality beyond what this device can show and the connection forces.
 * With the speed unknown, or every release fitting, the order is exactly as above. Speed never moves a release across
 * readiness or ahead of one that states a size it doesn't, and never reorders releases whose readiness nothing says
 * from an add-on that plays through a debrid service ([Described.mayNeedDownload]): such an add-on lists the ready ones
 * first, and a smaller one moved ahead could be one the service must download first, which doesn't play.
 *
 * Each stream's words are read once by [reader] (see [StreamReader]): ranking the same streams again with the same
 * reader, as each snapshot of a request is, reads only those it hasn't read. Traced as `releases.rank` with the number
 * of streams.
 */
public fun rankReleases(
    answers: List<AddonResponse<List<Stream>>>,
    details: List<SearchResult>,
    viewing: Viewing,
    device: PlaybackCapabilities,
    reader: StreamReader = StreamReader(),
): List<Release> =
    traced({ "releases.rank n=${answers.streamCount}" }) {
        val titleLanguage = viewing.titleLanguage?.let(SpokenLanguage::of)
        answers
            .flatMap { response -> releasesOf(response, details, device, viewing, reader) }
            .map { Ranked(it, distanceFrom(viewing.quality, it.height), it.isIn(titleLanguage)) }
            .sortedWith(
                compareBy(
                    { it.described.tooSmall },
                    { it.described.availability.rank },
                    { it.described.fit.wontPlay },
                    { !it.described.statesSize },
                    { !it.inTitleLanguage },
                    { it.distance },
                )
            )
            .reducedBehindMadeOfTheirHeight()
            .fittedTo(viewing, device)
            .map { it.described.release }
    }

/** How many streams these answers hold, for a trace label. */
internal val List<AddonResponse<List<Stream>>>.streamCount: Int
    get() = sumOf { (it.outcome as? Outcome.Success)?.value?.size ?: 0 }

internal val PlaybackFit.wontPlay: Boolean
    get() = this == PlaybackFit.WontPlay

/** Whether this release says it is in [language] and may be lifted for it (see [rankReleases], step 3). */
private fun Described.isIn(language: SpokenLanguage?): Boolean =
    language != null && !mayNeedDownload && language.isNamedIn(reading.spoken)

/**
 * A release with how far it is from the preferred quality, and whether it is in the language its title is watched in
 * ([Viewing.titleLanguage]).
 */
internal class Ranked(val described: Described, val distance: Int, val inTitleLanguage: Boolean = false)

/**
 * What comes before everything the viewer prefers (steps 1 to 4 of [rankReleases]): releases that share it are a run,
 * which the connection's speed may reorder (see [fittedTo]) and never leaves.
 */
internal data class Footing(val tooSmall: Boolean, val rank: Int, val wontPlay: Boolean, val statesSize: Boolean)

internal val Described.footing: Footing
    get() = Footing(tooSmall, availability.rank, fit.wontPlay, statesSize)

/** What makes releases equally ranked before their height and fit: a run of them shares it. */
private data class Group(val footing: Footing, val inTitleLanguage: Boolean, val distance: Int)

private val Ranked.group: Group
    get() = Group(described.footing, inTitleLanguage, distance)

/**
 * Within each run of equally ranked releases, those of one height are put as-made first, then reduced, each keeping its
 * order, into the places that height held. The rest of the run stays where it was.
 */
private fun List<Ranked>.reducedBehindMadeOfTheirHeight(): List<Ranked> {
    val result = toMutableList()
    var start = 0
    while (start < size) {
        var end = start + 1
        while (end < size && this[end].group == this[start].group) end++
        val slotsByHeight = (start until end).groupBy { this[it].described.release.quality.resolution?.height }
        for (slots in slotsByHeight.values) {
            val ordered = slots.map { this[it] }.sortedBy { it.described.fit == PlaybackFit.Reduced }
            slots.forEachIndexed { i, slot -> result[slot] = ordered[i] }
        }
        start = end
    }
    return result
}

/**
 * A release with what ranking reads of it more than once: what its words say ([reading]: its traits, the Search API's
 * details), how it plays, and whether it [mayNeedDownload].
 */
internal class Described(
    val release: Release,
    val reading: Reading,
    val fit: PlaybackFit,
    /**
     * Nothing says whether it is ready, but its add-on plays through a debrid service (one of its releases, or the
     * Search API, names one that may fetch first, see [mayFetchFirst]): it may be a release the service must download
     * first, which doesn't start. Only the add-on's own order tells, as such add-ons list the ready ones first, so
     * speed never reorders it (see [fittedTo]) and the player never steps down to it (see [lighterRelease]).
     */
    val mayNeedDownload: Boolean,
    /** Its stated size is too small to be the video's (see [isTooSmallFor]): a sample, a fake, a placeholder. */
    val tooSmall: Boolean = false,
) {
    val stream: Stream = release.stream
    val availability: ReleaseAvailability = release.availability
    val traits: ReleaseTraits = reading.traits

    /** Its height in lines as its words say it; null when they don't. */
    val height: Int?
        get() = reading.quality.resolution?.height

    val statesSize: Boolean
        get() = release.sizeBytes != null
}

/**
 * The playable releases in one add-on's [response], each described for ranking on [device], their words read by
 * [reader].
 */
internal fun releasesOf(
    response: AddonResponse<List<Stream>>,
    details: List<SearchResult>,
    device: PlaybackCapabilities,
    viewing: Viewing,
    reader: StreamReader,
): List<Described> {
    val known = if (response.addon.isAiostreams) details else emptyList()
    val streams = (response.outcome as? Outcome.Success)?.value.orEmpty()
    val readings = streams.mapIndexedNotNull { position, stream ->
        if (stream.source !is StreamSource.Url) null else IndexedValue(position, reader.readingOf(stream, known))
    }
    val throughService = readings.any { (_, read) -> read.availability.service?.let(::mayFetchFirst) == true }
    return readings.map { (position, read) ->
        val mayNeedDownload = throughService && read.availability.cached == null
        Described(
            read.releaseOf(response.addon, position, streams[position], viewing.runtime, mayNeedDownload),
            read,
            fitOf(read.traits, device),
            mayNeedDownload,
            tooSmall = isTooSmallFor(viewing.runtime, read.sizeBytes),
        )
    }
}

/**
 * What is known of [stream], the [position]th of [addon]'s answer, with the Search API's [detail] of it if any; its
 * bitrate is the Search API's, else its size over the video's [runtime] when that is known.
 */
public fun releaseOf(
    addon: Addon,
    position: Int,
    stream: Stream,
    detail: SearchResult?,
    runtime: Duration? = null,
): Release {
    val size = sizeOf(stream, detail)
    return Release(
        stream = stream,
        addon = addon,
        position = position,
        quality = qualityOf(stream, detail),
        availability = availabilityOf(stream, detail),
        sizeBytes = size,
        name = releaseNameOf(stream, detail),
        bitrateBps = bitrateOf(detail, size, runtime),
    )
}

/**
 * A release's bitrate: the Search API's [detail] of it, else its [size] over the video's [runtime]; null when neither.
 */
internal fun bitrateOf(detail: SearchResult?, size: Long?, runtime: Duration?): Long? =
    detail?.bitrate?.takeIf { it > 0 } ?: bitrateOf(size, runtime)
