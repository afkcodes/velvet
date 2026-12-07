package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.StreamSource
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test

/** As many threads as the owner's television has cores. */
private const val TELEVISION_CORES = 4

/**
 * What ranking the owner's large answers (three debrid add-ons, 400 streams each) costs on the JVM, stage by stage, and
 * the budgets it keeps. The stages are written per thousand streams to `build/reports/ranking-cost.txt`, with the
 * objects the main ones allocate.
 *
 * The budgets are generous for any machine that runs the tests, yet below what ranking cost before: on the machine they
 * were set on, the title page's rankings of these 1,200 streams took about 700 ms and 190 MB while every snapshot read
 * every stream again, about 60 ms and 21 MB once each stream was read once, and take about 27 ms and 15 MB now that the
 * expressions are screened; ranking them again once read takes about 1 ms.
 */
class RankingCostTest {
    private val links =
        LargeAnswers.flatMap { (it.outcome as Outcome.Success).value }.filter { it.source is StreamSource.Url }
    private val cores = threadsOf(TELEVISION_CORES)
    private val oneCore = threadsOf(1)

    @After
    fun closeThreads() {
        cores.close()
        oneCore.close()
    }

    /** A reader that has read every stream of the large answers, as the title page's has once they have all come. */
    private fun readAll(): StreamReader =
        StreamReader().also { rankReleases(LargeAnswers, emptyList(), MeasuredViewing, SdrTelevision, it) }

    private fun rankAgain(reader: StreamReader) {
        rankReleases(LargeAnswers, emptyList(), MeasuredViewing, SdrTelevision, reader)
    }

    @Test
    fun `ranking 1,200 streams again once they are read stays within 10 ms`() {
        val cost = costOf(::readAll, ::rankAgain)

        assertTrue("ranking again took ${cost.millis} ms", cost.millis < 10)
    }

    @Test
    fun `the title page's rankings of 1,200 streams stay within 100 ms and 18 MB`() {
        val cost = costOf({ StreamReader() }) { reader -> titlePageRanking(LargeAnswers) { reader } }

        assertTrue("the title page's rankings took ${cost.millis} ms", cost.millis < 100)
        assertTrue("the title page's rankings allocated ${cost.megabytes} MB", cost.megabytes < 18)
    }

    @Test
    fun `what each stage costs is written per thousand streams`() {
        val stages = readingStages() + rankingStages()
        val report = buildString {
            appendLine("Ranking cost per 1,000 streams on the JVM (${links.size} playable of $LargeAnswersStreams)")
            stages.forEach { (stage, cost) -> appendLine(line(stage, cost.perThousand(links.size))) }
        }
        File("build/reports").apply { mkdirs() }.resolve("ranking-cost.txt").writeText(report)
        println(report)

        val (once, again) = stages.takeLast(2).map { it.second }
        assertTrue(
            "one reader allocated ${once.megabytes} MB, reading again ${again.megabytes} MB",
            once.megabytes * 3 < again.megabytes,
        )
    }

    /** Decoding the answers, then each part of reading a stream on its own, then all of it once on 1 and 4 threads. */
    private fun readingStages(): List<Pair<String, Cost>> {
        val json = jsonOf(LargeAnswers)
        val texts = links.map { it.text }
        return listOf(
            "decode the add-ons' JSON" to costOf { decodeStreams(json) },
            "read: quality (resolution, dynamic range, audio)" to costOf { links.forEach { qualityOf(it, null) } },
            "read: ready or not, and the service (cache signs)" to
                costOf { links.forEach { availabilityOf(it, null) } },
            "read: size and name" to costOf { links.forEach { sizeOf(it, null) to releaseNameOf(it, null) } },
            "read: what playing takes (codec, Dolby Vision)" to costOf { links.forEach { traitsOf(it, null) } },
            "read: languages and cut (when the speed asks)" to
                costOf { texts.forEach { lacksLanguage(it, MeasuredViewing.audioLanguages) to editionOf(it) } },
            "read: all that ranking reads, once, by ranking" to
                countedCostOf({ StreamReader() }) { reader -> links.forEach { reader.readingOf(it, emptyList()) } },
            "read ahead: all of it, 1 thread" to countedCostOf({ StreamReader() }) { readAhead(it, oneCore, 1) },
            "read ahead: all of it, $TELEVISION_CORES threads" to
                countedCostOf({ StreamReader() }) { readAhead(it, cores, TELEVISION_CORES) },
        )
    }

    private fun readAhead(reader: StreamReader, on: kotlinx.coroutines.CoroutineDispatcher, threads: Int) {
        runBlocking { reader.readAhead(LargeAnswers, emptyList(), on, threads) }
    }

    /**
     * Ranking the first time and again, then the title page's rankings: answers read ahead on 1 and 4 threads as the
     * repository reads them, read by ranking with one reader, and read again for every ranking as before readers.
     */
    private fun rankingStages(): List<Pair<String, Cost>> =
        listOf(
            "rank, the first time (reads every stream)" to costOf { readAll() },
            "rank again, every stream read" to costOf(::readAll, ::rankAgain),
            "title page: answers read ahead, 1 thread" to
                countedCostOf({}) { titlePageReadAhead(LargeAnswers, oneCore, 1) },
            "title page: answers read ahead, $TELEVISION_CORES threads" to
                countedCostOf({}) { titlePageReadAhead(LargeAnswers, cores, TELEVISION_CORES) },
            "title page: 3 answers, captions, speed; one reader" to
                countedCostOf({ StreamReader() }) { reader -> titlePageRanking(LargeAnswers) { reader } },
            "title page: the same, every stream read again each time" to
                costOf { titlePageRanking(LargeAnswers) { StreamReader() } },
        )
}
