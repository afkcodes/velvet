package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Test

/** Ranking reads each stream's words once, however often the same streams are ranked again. */
class StreamReaderTest {
    private val three = threeAddons(seed = 21, torrentio = 120, comet = 150, stremThru = 90)
    private val aio = aiostreamsAnswer(seed = 22, count = 80)
    private val slow = Viewing(PreferredQuality.FullHd, listOf("eng", "en"), 20_000_000, FilmRuntime)
    private val titleInHindi = slow.copy(titleLanguage = "hin")

    /** Everything read, stream by stream, with the details it was read with. */
    private val read = mutableListOf<Pair<Stream, SearchResult?>>()
    private val reader = StreamReader { stream, detail -> readingOf(stream, detail).also { read += stream to detail } }

    private val List<AddonResponse<List<Stream>>>.links: List<Stream>
        get() = flatMap { (it.outcome as Outcome.Success).value }.filter { it.source is StreamSource.Url }

    @Test
    fun `answers ranked as they arrive are each read once, whatever else asks again`() {
        for (count in 1..three.size) {
            val arrived = three.take(count)
            rankReleases(arrived, emptyList(), Viewing(), SdrTelevision, reader)
            summarizeQuality(arrived, emptyList(), captions = false, SdrTelevision, reader)
            // The connection's speed becomes known, then the viewer picks a language for the title.
            rankReleases(arrived, emptyList(), slow, SdrTelevision, reader)
            rankReleases(arrived, emptyList(), titleInHindi, Phone, reader)
        }
        val playing = rankReleases(three, emptyList(), slow, SdrTelevision, reader).first { it.bitrateBps != null }
        lighterRelease(
            PlayingRelease(playing, checkNotNull(playing.bitrateBps)),
            three,
            emptyList(),
            slow,
            Phone,
            reader = reader,
        )

        assertEquals(three.links, read.map { it.first })
    }

    @Test
    fun `the Search API's details make only the AIOStreams releases they describe read again`() {
        val (answer, details) = aio
        val answers = listOf(answer) + three
        rankReleases(answers, emptyList(), slow, SdrTelevision, reader)
        val before = read.size

        rankReleases(answers, details, slow, SdrTelevision, reader)
        rankReleases(answers, details, Viewing(), SdrTelevision, reader)

        val described = listOf(answer).links.filter { stream -> details.detailsOf(stream) != null }
        assertEquals(answers.links.size, before)
        assertEquals(described, read.drop(before).map { it.first })
        assertEquals(described.map { details.detailsOf(it) }, read.drop(before).map { it.second })
    }

    @Test
    fun `releases read once rank exactly as releases read afresh`() {
        val (answer, details) = aio
        val answers = listOf(answer) + three
        rankReleases(answers, emptyList(), titleInHindi, SdrTelevision, reader)

        for (viewing in listOf(Viewing(), slow, titleInHindi)) {
            assertEquals(
                rankReleases(answers, details, viewing, SdrTelevision),
                rankReleases(answers, details, viewing, SdrTelevision, reader),
            )
        }
    }
}
