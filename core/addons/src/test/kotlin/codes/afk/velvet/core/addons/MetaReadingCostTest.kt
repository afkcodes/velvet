package codes.afk.velvet.core.addons

import codes.afk.velvet.core.addons.protocol.metaAnswerOf
import codes.afk.velvet.core.common.Outcome
import java.io.File
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What reading a big series' detail costs on the JVM: a long-running show from Cinemeta, 700 episodes with their plots
 * and stills (the answers that made a slow TV's Home collect a million objects at a time). A card or a hero reads it
 * without the episodes; a title's page reads it whole. The stages are written to `build/reports/meta-reading-cost.txt`.
 *
 * On the machine the budgets were set on, reading the whole detail took about 3.4 ms and 2.4 MB, and a card's read
 * about 0.3 ms and 0.04 MB: the budgets keep a card's read a small part of the whole one on any machine.
 */
class MetaReadingCostTest {
    private val body = bigSeries(EPISODES)
    private val kept = (metaAnswerOf(body) as Outcome.Success).value.value

    @Test
    fun `a card's read of a big series allocates a small part of what the whole read does`() {
        val whole = costOf { checkNotNull(kept.detail()) }
        val card = costOf { checkNotNull(kept.summary()) }

        assertTrue(
            "a card's read allocated ${card.megabytes} MB, the whole ${whole.megabytes} MB",
            card.megabytes * 10 < whole.megabytes,
        )
        assertTrue("a card's read took ${card.millis} ms", card.millis < 25)
    }

    @Test
    fun `picking the episode being watched costs about what the card's read does`() {
        val card = costOf { checkNotNull(kept.summary()) }
        val episode = costOf { checkNotNull(kept.summary("tt0903747:30:7")?.video) }

        assertTrue("picking an episode allocated ${episode.megabytes} MB", episode.megabytes < card.megabytes + 0.1)
    }

    @Test
    fun `what each stage costs is written`() {
        val stages =
            listOf(
                "keep the add-on's answer (cut to what Velvet reads)" to costOf { metaAnswerOf(body) },
                "a card's or a hero's read (no episodes)" to costOf { kept.summary() },
                "a card's read with the episode being watched" to costOf { kept.summary("tt0903747:30:7") },
                "a title page's read (all of it)" to costOf { kept.detail() },
            )
        val report = buildString {
            appendLine("Reading a series' detail on the JVM ($EPISODES episodes, ${body.length / KILO} KB of JSON)")
            stages.forEach { (stage, cost) ->
                appendLine(String.format(Locale.US, "%-56s %7.2f ms %8.3f MB", stage, cost.millis, cost.megabytes))
            }
        }
        File("build/reports").apply { mkdirs() }.resolve("meta-reading-cost.txt").writeText(report)
        println(report)

        assertTrue(stages.all { (_, cost) -> cost.millis >= 0 })
    }

    private companion object {
        const val EPISODES = 700
        const val EPISODES_A_SEASON = 20
        const val KILO = 1024

        /**
         * The recorded Breaking Bad answer with [count] episodes in seasons of [EPISODES_A_SEASON], as a long show has.
         */
        fun bigSeries(count: Int): String {
            val fixture = fixture("cinemeta-meta-series-tt0903747.json")
            val open = "\"videos\": ["
            val start = fixture.indexOf(open) + open.length
            val end = fixture.indexOf(']', fixture.indexOf("\"description\"", fixture.lastIndexOf("\"episode\"")))
            val pilot = fixture.substring(start, end).substringAfter("},").substringBefore("},") + "}"
            val episodes =
                (0 until count).joinToString(",") { i ->
                    val season = i / EPISODES_A_SEASON + 1
                    val number = i % EPISODES_A_SEASON + 1
                    pilot
                        .replace("tt0903747:1:1", "tt0903747:$season:$number")
                        .replace("\"season\": 1", "\"season\": $season")
                        .replace("\"episode\": 1", "\"episode\": $number")
                        .replace("\"number\": 1", "\"number\": $number")
                }
            return fixture.substring(0, start) + episodes + fixture.substring(end)
        }
    }
}
