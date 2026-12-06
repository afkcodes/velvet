package codes.afk.velvet.core.addons

import codes.afk.velvet.core.addons.protocol.StreamDto
import codes.afk.velvet.core.addons.protocol.StreamHintsDto
import codes.afk.velvet.core.addons.protocol.StreamsResponseDto
import codes.afk.velvet.core.addons.protocol.toModel
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.network.velvetJson
import java.lang.management.ManagementFactory
import java.util.Locale

// Timing what ranking costs on the JVM, with no benchmark library: a stage is run a few times to warm the JIT, then a
// few more, and the cheapest run counts (the others paid for the garbage collector or another test's work).

private const val WARM_UPS = 3
private const val RUNS = 5
private const val NANOS_PER_MILLI = 1e6
private const val BYTES_PER_MEGABYTE = 1e6
private const val PER = 1_000.0

/** What one run of a stage cost: its time in milliseconds and the bytes it allocated, in megabytes. */
data class Cost(val millis: Double, val megabytes: Double) {
    /** This cost for [streams] streams, as for a thousand. */
    fun perThousand(streams: Int): Cost = Cost(millis * PER / streams, megabytes * PER / streams)
}

private val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean

/**
 * The cheapest of [RUNS] runs of [stage], after [WARM_UPS] runs that warm the JIT; [setUp] runs untimed before each.
 */
fun <T> costOf(setUp: () -> T, stage: (T) -> Unit): Cost {
    repeat(WARM_UPS) { stage(setUp()) }
    return List(RUNS) {
            val input = setUp()
            val bytes = threads.currentThreadAllocatedBytes
            val started = System.nanoTime()
            stage(input)
            val millis = (System.nanoTime() - started) / NANOS_PER_MILLI
            Cost(millis, (threads.currentThreadAllocatedBytes - bytes) / BYTES_PER_MEGABYTE)
        }
        .minBy { it.millis }
}

/** [costOf] a [stage] that needs nothing set up. */
fun costOf(stage: () -> Unit): Cost = costOf({}) { stage() }

/** The owner's three debrid add-ons, 400 streams each: a large answer, as Torrentio, Comet and StremThru give. */
val LargeAnswers: List<AddonResponse<List<Stream>>> =
    threeAddons(seed = 7, torrentio = 400, comet = 400, stremThru = 400)

val LargeAnswersStreams: Int = LargeAnswers.sumOf { (it.outcome as Outcome.Success).value.size }

/** What a television on a measured connection asks: 1080p preferred, English, 25 Mb/s, the film's runtime known. */
val MeasuredViewing = Viewing(PreferredQuality.FullHd, listOf("eng", "en"), 25_000_000, FilmRuntime)

/**
 * What the title page ranks while it is shown, as `TitleSources` does: each add-on's answer as it arrives (with the
 * quality summed up for the badges), then once more when the subtitles say there are captions, then once more when the
 * connection's speed becomes known. [reader] gives the reader of each ranking: one for all (as the snapshots of one
 * request share), or a new one each time (as before readers).
 */
fun titlePageRanking(answers: List<AddonResponse<List<Stream>>>, reader: () -> StreamReader) {
    val unmeasured = MeasuredViewing.copy(speedBps = null)
    for (count in 1..answers.size) {
        val arrived = answers.take(count)
        rankReleases(arrived, emptyList(), unmeasured, SdrTelevision, reader())
        summarizeQuality(arrived, emptyList(), captions = false, SdrTelevision, reader())
    }
    rankReleases(answers, emptyList(), unmeasured, SdrTelevision, reader())
    summarizeQuality(answers, emptyList(), captions = true, SdrTelevision, reader())
    rankReleases(answers, emptyList(), MeasuredViewing, SdrTelevision, reader())
    summarizeQuality(answers, emptyList(), captions = true, SdrTelevision, reader())
}

/** [answers] as one add-on's JSON answer would carry them. */
fun jsonOf(answers: List<AddonResponse<List<Stream>>>): String =
    velvetJson.encodeToString(
        StreamsResponseDto.serializer(),
        StreamsResponseDto(answers.flatMap { (it.outcome as Outcome.Success).value }.map { it.toDto() }),
    )

/** Reads an add-on's JSON answer as the client does. */
fun decodeStreams(json: String): List<Stream> =
    velvetJson.decodeFromString(StreamsResponseDto.serializer(), json).toModel()

private fun Stream.toDto() =
    StreamDto(
        url = (source as? StreamSource.Url)?.url,
        infoHash = (source as? StreamSource.Torrent)?.infoHash,
        name = name,
        description = description,
        behaviorHints = StreamHintsDto(hints.bingeGroup, hints.filename, hints.videoSize),
    )

/** "decode JSON 2.3 ms 1.7 MB", for a table. */
fun line(stage: String, cost: Cost): String =
    String.format(Locale.ROOT, "%-58s %8.2f ms %8.2f MB", stage, cost.millis, cost.megabytes)
