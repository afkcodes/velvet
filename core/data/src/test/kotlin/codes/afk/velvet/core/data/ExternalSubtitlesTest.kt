package codes.afk.velvet.core.data

import codes.afk.velvet.core.testing.subtitle
import org.junit.Assert.assertEquals
import org.junit.Test

class ExternalSubtitlesTest {
    private val english = listOf("eng", "en")

    @Test
    fun `the stream's own subtitles come first, then the add-ons' in the preferred language`() {
        val own = subtitle("spa", url = "https://subs.example.net/own.srt")
        val fromAddon = subtitle("eng", url = "https://subs.example.net/a.srt")

        val merged = mergeSubtitles(listOf(own), mapOf("eng" to listOf(fromAddon)), english)

        assertEquals(listOf(own, fromAddon), merged)
    }

    @Test
    fun `languages nobody prefers are left out, so a title does not load a hundred files`() {
        val merged =
            mergeSubtitles(
                emptyList(),
                mapOf("fra" to listOf(subtitle("fra")), "eng" to listOf(subtitle("eng"))),
                english,
            )

        assertEquals(listOf("eng"), merged.map { it.language })
    }

    @Test
    fun `a language in either spelling matches the preferred one`() {
        val merged = mergeSubtitles(emptyList(), mapOf("en" to listOf(subtitle("en"))), english)

        assertEquals(1, merged.size)
    }

    @Test
    fun `at most three per language`() {
        val many = (1..8).map { subtitle("eng", url = "https://subs.example.net/$it.srt") }

        val merged = mergeSubtitles(emptyList(), mapOf("eng" to many), english)

        assertEquals(many.take(3), merged)
    }

    @Test
    fun `a file the stream already offers is not offered twice`() {
        val same = subtitle("eng", url = "https://subs.example.net/same.srt")

        val merged = mergeSubtitles(listOf(same), mapOf("eng" to listOf(same)), english)

        assertEquals(listOf(same), merged)
    }
}
