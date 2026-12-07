package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.DolbyVisionPlayback
import codes.afk.velvet.core.model.DolbyVisionProfile
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.VideoCodec
import java.io.File
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** A 2K television with no HDR, a Dolby Vision decoder for nothing but base layers, and no AV1 decoder. */
internal val SdrTelevision =
    FakeDevice(
        dolbyVision =
            mapOf(
                DolbyVisionProfile.Profile5 to DolbyVisionPlayback.None,
                DolbyVisionProfile.Profile7 to DolbyVisionPlayback.BaseLayer,
                DolbyVisionProfile.Profile8 to DolbyVisionPlayback.BaseLayer,
            ),
        screen = emptySet(),
        maxHeight = mapOf(VideoCodec.Av1 to 0),
        screenLines = Resolution.FullHd.height,
    )

/** A film's runtime, as the synthetic releases are of one. */
internal val FilmRuntime = 166.minutes

/**
 * The order of releases, the release Play picks, the best quality summed up and the step down, on made-up answers of
 * the debrid add-ons (see [SyntheticStreams]), exactly as they were before ranking read each stream once: the golden
 * file was written by the ranking that read every stream again each time.
 */
class RankingGoldenTest {
    @Test
    fun `ranking, the quality summed up and the step down are what they were`() {
        assertGolden(goldenRendering { StreamReader() })
    }

    @Test
    fun `with one reader for all of it, as the snapshots of a request share one, they are the same`() {
        val shared = StreamReader()
        // AIOStreams' releases are read first without the Search API's details, as they are before the details come.
        rankReleases(WithAio, emptyList(), Viewing(), SdrTelevision, shared)

        assertGolden(goldenRendering { shared })
    }

    @Test
    fun `with every answer read ahead on four threads, as the repository reads them, they are the same`() {
        val shared = StreamReader()
        threadsOf(threads = 4).use { cores ->
            runBlocking {
                // As they arrive: AIOStreams' releases before the Search API's details, then again with them.
                for (count in 1..WithAio.size) shared.readAhead(
                    WithAio.take(count),
                    emptyList(),
                    cores,
                    parallelism = 4,
                )
                shared.readAhead(WithAio, AioAnswer.second, cores, parallelism = 4)
            }
        }

        assertGolden(goldenRendering { shared })
    }

    private fun assertGolden(actual: String) {
        val expected = object {}.javaClass.getResource("/fixtures/$GOLDEN")?.readText()
        // On a difference, the new rendering is kept beside the build to compare.
        if (actual != expected) File("build/golden").apply { mkdirs() }.resolve(GOLDEN).writeText(actual)
        assertEquals(expected, actual)
    }
}

private const val GOLDEN = "golden-ranking.txt"

/** One way of ranking the made-up answers: what the viewer asks and the device plays. */
private class Scenario(val name: String, val viewing: Viewing, val device: PlaybackCapabilities)

private val Scenarios =
    listOf(
        Scenario("nothing known, on an SDR television", Viewing(), SdrTelevision),
        Scenario(
            "1080p preferred at 25 Mb/s in English, on an SDR television",
            Viewing(PreferredQuality.FullHd, listOf("eng", "en"), 25_000_000, FilmRuntime),
            SdrTelevision,
        ),
        Scenario(
            "4K preferred at 60 Mb/s, the title watched in Hindi, on a phone",
            Viewing(PreferredQuality.Uhd, listOf("hin", "hi"), 60_000_000, FilmRuntime, titleLanguage = "hin"),
            Phone,
        ),
        Scenario(
            "best at 12 Mb/s in Italian, on a device that plays everything",
            Viewing(PreferredQuality.Best, listOf("ita", "it"), 12_000_000, FilmRuntime),
            PlaysEverything,
        ),
    )

private val Three = threeAddons(seed = 11, torrentio = 100, comet = 120, stremThru = 90)
private val AioAnswer = aiostreamsAnswer(seed = 12, count = 90)
private val WithAio = listOf(AioAnswer.first) + Three

/** Everything the golden file holds, rendered from the made-up answers, their words read by the [reader] given. */
private fun goldenRendering(reader: () -> StreamReader): String = buildString {
    val details = AioAnswer.second
    for (scenario in Scenarios) {
        appendLine("## ${scenario.name}: the three add-ons")
        renderScenario(Golden(Three, emptyList(), scenario, reader), withFacts = false)
        appendLine("## ${scenario.name}: AIOStreams with its details, then the three")
        renderScenario(Golden(WithAio, details, scenario, reader), withFacts = scenario === Scenarios[1])
    }
    appendLine("## arriving one by one, 1080p preferred at 25 Mb/s on an SDR television")
    for (count in 1..WithAio.size) {
        appendLine("$count answers:")
        renderOrder(rankReleases(WithAio.take(count), details, Scenarios[1].viewing, SdrTelevision, reader()))
    }
}

/** Answers with the Search API's [details], ranked for a [scenario], their words read by [reader]. */
private class Golden(
    val answers: List<AddonResponse<List<Stream>>>,
    val details: List<SearchResult>,
    val scenario: Scenario,
    val reader: () -> StreamReader,
)

private fun StringBuilder.renderScenario(golden: Golden, withFacts: Boolean) {
    val answers = golden.answers
    val details = golden.details
    val viewing = golden.scenario.viewing
    val device = golden.scenario.device
    val ranked = rankReleases(answers, details, viewing, device, golden.reader())
    renderOrder(ranked)
    appendLine("picks: ${ranked.firstOrNull()?.let(::facts)}")
    appendLine("summary: ${summarizeQuality(answers, details, captions = false, device, golden.reader())}")
    val playing = ranked.firstNotNullOfOrNull { release -> release.bitrateBps?.let { PlayingRelease(release, it) } }
    if (playing != null) {
        val lighter = lighterRelease(playing, answers, details, viewing, device, reader = golden.reader())
        appendLine("steps down from ${playing.release.key} to ${lighter?.key}")
    }
    if (withFacts) ranked.sortedBy { it.key }.forEach { appendLine(facts(it)) }
}

private fun StringBuilder.renderOrder(ranked: List<Release>) {
    ranked.chunked(KEYS_PER_LINE).forEach { line -> appendLine(line.joinToString(" ") { it.key }) }
}

private const val KEYS_PER_LINE = 20

private val Release.key: String
    get() = "${addon.manifest.id}/$position"

private fun facts(release: Release): String =
    with(release) {
        listOf(
                key,
                "${quality.resolution} ${quality.dynamicRange} ${quality.audio}",
                "${availability.cached} ${availability.service}",
                "$sizeBytes $bitrateBps ${if (mayNeedDownload) "may need a download" else ""}".trim(),
                name,
            )
            .joinToString(" | ")
    }
