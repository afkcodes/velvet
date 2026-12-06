package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.StreamSource
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What ranking the owner's large answers (three debrid add-ons, 400 streams each) costs on the JVM, stage by stage, and
 * the budgets it keeps. The stages are written per thousand streams to `build/reports/ranking-cost.txt`.
 *
 * The budgets are generous for any machine that runs the tests, yet far below what ranking cost while it read every
 * stream again for each snapshot: on the machine they were set on, the title page's rankings of these 1,200 streams
 * took about 700 ms and 190 MB then, and take about 60 ms and 22 MB now; ranking them again took about 150 ms then and
 * takes under 1 ms now.
 */
class RankingCostTest {
    private val links =
        LargeAnswers.flatMap { (it.outcome as Outcome.Success).value }.filter { it.source is StreamSource.Url }

    /** A reader that has read every stream of the large answers, as the title page's has once they have all come. */
    private fun readAll(): StreamReader =
        StreamReader().also { rankReleases(LargeAnswers, emptyList(), MeasuredViewing, SdrTelevision, it) }

    private fun rankAgain(reader: StreamReader) {
        rankReleases(LargeAnswers, emptyList(), MeasuredViewing, SdrTelevision, reader)
    }

    @Test
    fun `ranking 1,200 streams again once they are read stays within 25 ms`() {
        val cost = costOf(::readAll, ::rankAgain)

        assertTrue("ranking again took ${cost.millis} ms", cost.millis < 25)
    }

    @Test
    fun `the title page's rankings of 1,200 streams stay within 350 ms and 60 MB`() {
        val cost = costOf({ StreamReader() }) { reader -> titlePageRanking(LargeAnswers) { reader } }

        assertTrue("the title page's rankings took ${cost.millis} ms", cost.millis < 350)
        assertTrue("the title page's rankings allocated ${cost.megabytes} MB", cost.megabytes < 60)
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

    /** Decoding the answers, then each part of reading a stream on its own, then all of it once. */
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
            "read: all that ranking reads of a stream, once" to
                costOf({ StreamReader() }) { reader -> links.forEach { reader.readingOf(it, emptyList()) } },
        )
    }

    /** Ranking the first time and again, then the title page's rankings with one reader and reading again each time. */
    private fun rankingStages(): List<Pair<String, Cost>> =
        listOf(
            "rank, the first time (reads every stream)" to costOf { readAll() },
            "rank again, every stream read" to costOf(::readAll, ::rankAgain),
            "title page: 3 answers, captions, speed; one reader" to
                costOf({ StreamReader() }) { reader -> titlePageRanking(LargeAnswers) { reader } },
            "title page: the same, every stream read again each time" to
                costOf { titlePageRanking(LargeAnswers) { StreamReader() } },
        )
}
