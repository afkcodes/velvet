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
import javax.management.ObjectName
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking

// Timing what ranking costs on the JVM, with no benchmark library: a stage is run a few times to warm the JIT, then a
// few more, and the cheapest run counts (the others paid for the garbage collector or another test's work).

private const val WARM_UPS = 3
private const val RUNS = 5
private const val NANOS_PER_MILLI = 1e6
private const val BYTES_PER_MEGABYTE = 1e6
private const val PER = 1_000.0

/**
 * What one run of a stage cost: its wall time in milliseconds, the bytes it allocated on every thread, in megabytes,
 * and the objects it allocated (null when they could not be counted, see [objectsOf]).
 */
data class Cost(val millis: Double, val megabytes: Double, val objects: Long? = null) {
    /** This cost for [streams] streams, as for a thousand. */
    fun perThousand(streams: Int): Cost =
        Cost(millis * PER / streams, megabytes * PER / streams, objects?.let { (it * PER / streams).toLong() })
}

private val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean

/** The bytes every live thread has allocated so far: a stage may read on other threads than the caller's. */
private fun allocatedBytes(): Long = threads.getThreadAllocatedBytes(threads.allThreadIds).filter { it > 0 }.sum()

/**
 * The cheapest of [RUNS] runs of [stage], after [WARM_UPS] runs that warm the JIT; [setUp] runs untimed before each.
 */
fun <T> costOf(setUp: () -> T, stage: (T) -> Unit): Cost {
    repeat(WARM_UPS) { stage(setUp()) }
    return List(RUNS) {
            val input = setUp()
            val bytes = allocatedBytes()
            val started = System.nanoTime()
            stage(input)
            val millis = (System.nanoTime() - started) / NANOS_PER_MILLI
            Cost(millis, (allocatedBytes() - bytes) / BYTES_PER_MEGABYTE)
        }
        .minBy { it.millis }
}

/** [costOf] with the objects one more run allocates counted (see [objectsOf]). */
fun <T> countedCostOf(setUp: () -> T, stage: (T) -> Unit): Cost =
    costOf(setUp, stage).copy(objects = objectsOf { stage(setUp()) })

private val diagnostics = ObjectName("com.sun.management:type=DiagnosticCommand")

/** Every object on the heap, garbage included, as the JVM's class histogram counts them. */
private fun heapObjects(): Long {
    val histogram =
        ManagementFactory.getPlatformMBeanServer()
            .invoke(
                diagnostics,
                "gcClassHistogram",
                arrayOf<Any>(arrayOf("-all")),
                arrayOf(Array<String>::class.java.name),
            ) as String
    return histogram.lineSequence().last { it.trimStart().startsWith("Total") }.trim().split(Regex("\\s+"))[1].toLong()
}

private fun collections(): Long = ManagementFactory.getGarbageCollectorMXBeans().sumOf { it.collectionCount }

/**
 * The objects [stage] allocates: the heap's objects, garbage included, counted before and after it, between two
 * collections, less what counting itself leaves. Null when a collection came between every time it was tried. The JIT
 * removes some short-lived objects that ART allocates, so on a device the count is higher.
 */
fun objectsOf(stage: () -> Unit): Long? {
    repeat(COUNT_TRIES) {
        System.gc()
        val collected = collections()
        val first = heapObjects()
        val counting = heapObjects() - first
        val before = heapObjects()
        stage()
        val after = heapObjects()
        if (collections() == collected) return after - before - counting
    }
    return null
}

private const val COUNT_TRIES = 3

/**
 * The title page's rankings as the repository feeds them: each answer read ahead on [cores] threads as it arrives (see
 * [StreamReader.readAhead]), then ranked and summed up, then ranked again for the captions and the speed.
 */
fun titlePageReadAhead(answers: List<AddonResponse<List<Stream>>>, cores: CoroutineDispatcher, threads: Int) {
    val reader = StreamReader()
    runBlocking {
        for (count in 1..answers.size) reader.readAhead(answers.take(count), emptyList(), cores, threads)
    }
    titlePageRanking(answers) { reader }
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

/** "decode JSON 2.3 ms 1.7 MB 41,000 objects", for a table. */
fun line(stage: String, cost: Cost): String =
    String.format(Locale.ROOT, "%-58s %8.2f ms %8.2f MB", stage, cost.millis, cost.megabytes) +
        cost.objects?.let { String.format(Locale.ROOT, " %,10d objects", it) }.orEmpty()
