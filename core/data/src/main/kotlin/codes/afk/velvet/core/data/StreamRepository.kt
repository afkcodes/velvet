package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.StreamReader
import codes.afk.velvet.core.addons.Viewing
import codes.afk.velvet.core.addons.rankReleases
import codes.afk.velvet.core.addons.summarizeQuality
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import kotlinx.coroutines.flow.Flow

/** What AIOStreams' Search API said, which is optional and arrives separately from the streams. */
public sealed interface SearchDetails {
    /** No AIOStreams account is set, so the Search API isn't asked. */
    public data object NotConfigured : SearchDetails

    /** The Search API hasn't answered yet. */
    public data object Loading : SearchDetails

    /** The structured details of every release AIOStreams found, in its order. */
    public data class Loaded(val results: List<SearchResult>) : SearchDetails

    /** The Search API failed; the streams stand on their own. */
    public data class Failed(val error: DomainError) : SearchDetails
}

/** The releases AIOStreams' Search API described, in its order; empty until it answers, or when it can't. */
public val SearchDetails.described: List<SearchResult>
    get() = (this as? SearchDetails.Loaded)?.results.orEmpty()

/** Everything known so far about where to watch a video: the add-ons' streams and the Search API's details. */
public data class StreamResults(val sources: AddonResponses<List<Stream>>, val details: SearchDetails) {
    /**
     * What has been read of the streams' words, shared by every snapshot of one request, so ranking them again as more
     * arrive reads each stream once (see [StreamReader]). It says nothing of what the results are, so it is no part of
     * comparing or copying them.
     */
    internal var reader: StreamReader = StreamReader()
        private set

    /** Results whose streams are read by [reader], the one of the request they are a snapshot of. */
    internal constructor(
        sources: AddonResponses<List<Stream>>,
        details: SearchDetails,
        reader: StreamReader,
    ) : this(sources, details) {
        this.reader = reader
    }
}

/**
 * The playable releases that have arrived, best first for the [viewing] (the viewer's preferred quality, the
 * connection's speed: see [ViewingLoader]) and what [device] plays (see `rankReleases`): the first is what Play starts
 * by itself, and the one after it is the next best.
 */
public fun StreamResults.ranked(viewing: Viewing, device: PlaybackCapabilities): List<Release> =
    rankReleases(sources.answered, details.described, viewing, device, reader)

/**
 * The best quality the releases that have arrived offer on [device], with [captions] when subtitles exist (see
 * `summarizeQuality`); null while no release the player can open has arrived.
 */
public fun StreamResults.summary(captions: Boolean, device: PlaybackCapabilities): QualitySummary? =
    summarizeQuality(sources.answered, details.described, captions, device, reader)

/** Streams for a movie or an episode. Ranking and grouping are the stream picker's job (phase 3). */
public interface StreamRepository {
    /**
     * Streams for [videoId] (a movie id, or an episode id such as `tt0903747:1:1`) from every add-on that serves it,
     * asked in parallel, with AIOStreams first. Emits a snapshot each time an add-on answers; the Search API's details
     * are asked at the same time when an AIOStreams account is set, and join the snapshots when they arrive. Streams
     * that are restricted to other countries than the device's are left out. Completes when everything has answered.
     */
    public fun streams(type: ContentType, videoId: String): Flow<StreamResults>
}
