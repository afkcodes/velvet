package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.ReleaseAvailability
import codes.afk.velvet.core.model.ReleaseTraits
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import java.util.IdentityHashMap
import kotlin.time.Duration

/**
 * Reads the add-ons' streams for ranking, each once. What a stream says of itself (its quality, whether it is ready,
 * its size and name, what playing it takes, its cut and its languages) is read with regular expressions over all its
 * words: that is most of what ranking costs, and a video's releases are ranked again and again while they arrive (each
 * add-on's answer, the Search API's details, the viewer's choices, the connection's speed). A reader keeps what it read
 * of each stream, so ranking again reads only the streams it hasn't read yet: an add-on's answer costs its own streams
 * and the Search API's details cost AIOStreams' own. One reader serves the snapshots of one request (they share their
 * streams); it may be used from several threads.
 */
public class StreamReader internal constructor(private val read: (Stream, SearchResult?) -> Reading) {
    /** A reader that reads streams as ranking does. */
    public constructor() : this(::readingOf)

    private val readings = IdentityHashMap<Stream, Kept>()

    /** What was read of a stream, with the details list it was read against. */
    private class Kept(val details: List<SearchResult>, val reading: Reading)

    /**
     * What [stream] says of itself, with the Search API's details of it among [details] (AIOStreams' answers only; for
     * any other add-on's, none). Read the first time it is asked for, and again only when its details change.
     */
    internal fun readingOf(stream: Stream, details: List<SearchResult>): Reading =
        synchronized(readings) {
            val kept = readings[stream]
            if (kept != null && kept.details === details) return kept.reading
            val detail = details.detailsOf(stream)
            val reading = kept?.reading?.takeIf { it.detail == detail } ?: read(stream, detail)
            readings[stream] = Kept(details, reading)
            reading
        }
}

/**
 * What one stream says of itself, read once (see [StreamReader]), with the Search API's [detail] of it when AIOStreams
 * described it: everything ranking and the quality summed up read of a stream's words.
 */
internal class Reading(
    private val stream: Stream,
    val detail: SearchResult?,
    val quality: QualitySummary,
    val availability: ReleaseAvailability,
    val sizeBytes: Long?,
    val name: String?,
    val traits: ReleaseTraits,
) {
    /** Everything that names it: the stream's own words and, from the Search API, its file's name. */
    val text: String
        get() = detail?.filename?.let { "${stream.text}\n$it" } ?: stream.text

    // Read only when ranking asks: when the connection makes it choose another release, or the title is watched in a
    // language of the viewer's picking.

    /** The languages it says its sound is in (see [SpokenIn]). */
    val spoken: SpokenIn by lazy { SpokenIn(text) }

    /** The cut it is (see [editionOf]). */
    val edition: Edition? by lazy { editionOf(text) }

    /**
     * This stream as a release: the [position]th of [addon]'s answer, for a video [runtime] long, whose add-on makes it
     * one that [mayNeedDownload] (see [Described.mayNeedDownload]).
     */
    fun releaseOf(addon: Addon, position: Int, stream: Stream, runtime: Duration?, mayNeedDownload: Boolean): Release =
        Release(
            stream = stream,
            addon = addon,
            position = position,
            quality = quality,
            availability = availability,
            sizeBytes = sizeBytes,
            name = name,
            bitrateBps = bitrateOf(detail, sizeBytes, runtime),
            mayNeedDownload = mayNeedDownload,
        )
}

/** Reads what [stream] says of itself, with the Search API's [detail] of it (see [Reading]). */
internal fun readingOf(stream: Stream, detail: SearchResult?): Reading {
    val text = stream.text
    val quality = qualityOf(stream, detail, text)
    return Reading(
        stream = stream,
        detail = detail,
        quality = quality,
        availability = availabilityOf(stream, detail),
        sizeBytes = sizeOf(stream, detail),
        name = releaseNameOf(stream, detail),
        traits = traitsOf(detail, quality, text),
    )
}
