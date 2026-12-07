package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.Tracing
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.ReleaseAvailability
import codes.afk.velvet.core.model.ReleaseTraits
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource
import java.util.IdentityHashMap
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** A stream whose reading takes this long or longer is marked in a trace, with how much it says. */
private const val SLOW_READ_MILLIS = 20L

private const val NANOS_PER_MILLI = 1_000_000L

/** Fewer streams than this are read together: a chunk must be worth handing to another thread. */
private const val SMALLEST_CHUNK = 16

/** Chunks per thread, so a thread that drew quick streams takes another chunk while one with slow streams works on. */
private const val CHUNKS_PER_THREAD = 2

/**
 * Reads the add-ons' streams for ranking, each once. What a stream says of itself (its quality, whether it is ready,
 * its size and name, what playing it takes, its cut and its languages) is read with regular expressions over all its
 * words: that is most of what ranking costs, and a video's releases are ranked again and again while they arrive (each
 * add-on's answer, the Search API's details, the viewer's choices, the connection's speed). A reader keeps what it read
 * of each stream, so ranking again reads only the streams it hasn't read yet: an add-on's answer costs its own streams
 * and the Search API's details cost AIOStreams' own. One reader serves the snapshots of one request (they share their
 * streams); it may be used from several threads, and [readAhead] reads a new answer on all of them.
 */
public class StreamReader internal constructor(private val read: (Stream, SearchResult?) -> Reading) {
    /** A reader that reads streams as ranking does. */
    public constructor() : this(::readingOf)

    private val readings = IdentityHashMap<Stream, Kept>()

    /** What was read of a stream, with the details list it was read against. */
    private class Kept(val details: List<SearchResult>, val reading: Reading)

    /** A stream to read against [details], and what was read of it against others, if anything. */
    private class Due(val stream: Stream, val details: List<SearchResult>, val before: Reading?)

    /**
     * What [stream] says of itself, with the Search API's details of it among [details] (AIOStreams' answers only; for
     * any other add-on's, none). Read the first time it is asked for, and again only when its details change.
     */
    internal fun readingOf(stream: Stream, details: List<SearchResult>): Reading =
        synchronized(readings) {
            val kept = readings[stream]
            if (kept != null && kept.details === details) return kept.reading
            freshReading(Due(stream, details, kept?.reading)).also { readings[stream] = Kept(details, it) }
        }

    /**
     * Reads ahead of ranking every playable stream of [answers] this reader hasn't read (with the Search API's
     * [details] for AIOStreams' answers), in chunks read at once on [dispatcher], at most [parallelism] at a time: a
     * television's four slow cores read an answer of hundreds of streams in about a quarter of the time one does.
     * Ranking them afterwards reads nothing. What is read is what ranking would read, so reading ahead, and in which
     * order, changes nothing it ranks. Traced as `streams.readAhead` with the streams due and the chunks, each chunk as
     * `streams.read` on the thread that reads it, with its streams and the characters they say, and a stream that takes
     * long as `streams.readSlow` (see [timedRead]).
     */
    public suspend fun readAhead(
        answers: List<AddonResponse<List<Stream>>>,
        details: List<SearchResult>,
        dispatcher: CoroutineDispatcher,
        parallelism: Int = Runtime.getRuntime().availableProcessors(),
    ) {
        val due = dueIn(answers, details)
        if (due.isEmpty()) return
        val lanes = parallelism.coerceAtLeast(1)
        val chunk = maxOf(SMALLEST_CHUNK, (due.size + lanes * CHUNKS_PER_THREAD - 1) / (lanes * CHUNKS_PER_THREAD))
        val lane = dispatcher.limitedParallelism(lanes)
        val chunks = due.chunked(chunk)
        val read =
            tracedAsync({ "streams.readAhead n=${due.size} chunks=${chunks.size}" }) {
                coroutineScope {
                    chunks
                        .map { part ->
                            async(lane) {
                                traced({ "streams.read n=${part.size} chars=${part.sumOf { it.stream.chars }}" }) {
                                    part.map { it to freshReading(it) }
                                }
                            }
                        }
                        .awaitAll()
                }
            }
        synchronized(readings) { read.forEach { part -> part.forEach { (it, reading) -> keep(it, reading) } } }
    }

    /** The playable streams of [answers] not read against the details they are to be read with. */
    private fun dueIn(answers: List<AddonResponse<List<Stream>>>, details: List<SearchResult>): List<Due> =
        synchronized(readings) {
            answers.flatMap { response ->
                val known = if (response.addon.isAiostreams) details else emptyList()
                (response.outcome as? Outcome.Success)
                    ?.value
                    .orEmpty()
                    .filter { it.source is StreamSource.Url }
                    .mapNotNull { stream ->
                        val kept = readings[stream]
                        if (kept != null && kept.details === known) null else Due(stream, known, kept?.reading)
                    }
            }
        }

    private fun keep(due: Due, reading: Reading) {
        readings[due.stream] = Kept(due.details, reading)
    }

    /** What [due] says, read again only when its details are not those it was read with. */
    private fun freshReading(due: Due): Reading {
        val detail = due.details.detailsOf(due.stream)
        return due.before?.takeIf { it.detail == detail } ?: timedRead(due.stream, detail)
    }

    /**
     * [read] of [stream], timed while a trace is recorded: a reading of [SLOW_READ_MILLIS] or more is marked after it
     * as `streams.readSlow`, with how many characters the stream says and how long it took.
     */
    private fun timedRead(stream: Stream, detail: SearchResult?): Reading {
        if (!Tracing.current.isEnabled) return read(stream, detail)
        val started = System.nanoTime()
        val reading = read(stream, detail)
        val millis = (System.nanoTime() - started) / NANOS_PER_MILLI
        if (millis >= SLOW_READ_MILLIS) traced({ "streams.readSlow chars=${stream.chars} ms=$millis" }) {}
        return reading
    }
}

/**
 * What one stream says of itself, read once (see [StreamReader]), with the Search API's [detail] of it when AIOStreams
 * described it: everything ranking and the quality summed up read of a stream's words.
 */
internal class Reading(
    val detail: SearchResult?,
    val quality: QualitySummary,
    val availability: ReleaseAvailability,
    val sizeBytes: Long?,
    val name: String?,
    val traits: ReleaseTraits,
    /**
     * Everything that names it: the stream's own words and, from the Search API, its file's name. Kept from reading the
     * rest, as ranking reads its cut and languages from it whenever the connection's speed is known.
     */
    val text: String,
) {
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
    val read = stream.forReading()
    val text = read.text
    val quality = qualityOf(read, detail, text)
    return Reading(
        detail = detail,
        quality = quality,
        availability = availabilityOf(read, detail),
        sizeBytes = sizeOf(read, detail),
        name = releaseNameOf(read, detail),
        traits = traitsOf(detail, quality, text),
        text = detail?.filename?.let { lines(text, it) } ?: text,
    )
}
