package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Below this a time is mostly the clock's noise, and its growth is not weighed. */
private const val NOISE_MICROS = 500.0

/** 16 KB may take this many times as long as 4 KB: four is linear. */
private const val MOST_GROWTH = 5.0

/**
 * No text makes reading a stream slow: every pattern reading uses takes time in proportion to the text it searches,
 * however hard the text (see [AdversarialUnits]), and reading a stream reads at most a few kilobytes of it.
 */
class ReadingScaleTest {
    private fun micros(block: () -> Unit): Double {
        repeat(3) { block() }
        return List(9) {
                val started = System.nanoTime()
                block()
                (System.nanoTime() - started) / 1e3
            }
            .min()
    }

    private fun stream(name: String?, description: String?, filename: String? = null) =
        Stream(
            StreamSource.Url("https://cdn.example.net/play/1/video.mkv"),
            name,
            description,
            emptyList(),
            StreamHints(null, filename, null, null, emptyMap(), emptyMap(), emptyList()),
        )

    /** Every search reading makes: each screened expression, and the words read without one. */
    private fun searches(): List<Pair<String, (String) -> Any?>> {
        readingOf(stream("[RD+] Torrentio", "x"), null).also {
            it.spoken.lacks(listOf("en"))
            it.edition
        }
        val hindi = checkNotNull(SpokenLanguage.of("hin"))
        return Screened.all.map { expression ->
            expression.regex.pattern to { text: String -> expression.findAll(text) }
        } +
            listOf(
                "language words" to { text -> audioLanguagesOf(text) },
                "a title's language" to { text -> hindi.isNamedIn(text) },
                "the cut" to { text -> editionOf(text) },
                "cache signs in a name" to { text -> cacheSaidBy(stream(text, null)) },
                "cache signs in a description" to { text -> cacheSaidBy(stream("[RD] x", text)) },
            )
    }

    @Test
    fun `every search takes time in proportion to the text, and little of it`() {
        val quarter = adversarialTexts(length = 4_096)
        val whole = adversarialTexts(length = 16_384)
        for ((search, find) in searches()) {
            for ((family, text) in whole) {
                val small = micros { find(quarter.getValue(family)) }
                val large = micros { find(text) }
                val said = "$search over 16 KB of $family: $large µs, against $small µs over 4 KB"
                assertTrue(said, large < 25_000)
                assertTrue(said, large < NOISE_MICROS || large <= small * MOST_GROWTH)
            }
        }
    }

    @Test
    fun `a long run of signs overflows nothing`() {
        val signs = repeatedTo(AdversarialUnits.getValue("sign runs, no tag"), 65_536)
        for ((_, find) in searches()) find(signs)
    }

    @Test
    fun `a stream that says a megabyte is read as quickly as one that says a few kilobytes`() {
        for ((family, text) in adversarialTexts(length = 1_048_576)) {
            val huge = stream(text, text, text)
            val read = micros { readingOf(huge, null) }

            assertTrue("reading a megabyte of $family took $read µs", read < 10_000)
            val name = cut(text, NAME_HEAD, NAME_TAIL)
            val kept = stream(name, cut(text, DESCRIPTION_HEAD, DESCRIPTION_TAIL), name)
            assertEquals(readingOf(kept, null).quality, readingOf(huge, null).quality)
            assertEquals(readingOf(kept, null).availability, readingOf(huge, null).availability)
        }
    }

    @Test
    fun `reading reads a description's start and end, and all of a usual one`() {
        val usual = stream("[RD+] Torrentio\n4k DV | HDR", "Dune.Part.Two.2024.2160p\n👤 12 💾 58.4 GB", "a.mkv")
        assertSame(usual, usual.forReading())

        val long =
            "Dune.Part.Two.2024.2160p.REMUX\n" + "file.mkv\n".repeat(1_000) + "👤 12 💾 58.4 GB ⚙️ X\n🇮🇳 / 🇬🇧"
        val read = stream("x", long).forReading()
        assertTrue(checkNotNull(read.description).length <= DESCRIPTION_HEAD + DESCRIPTION_TAIL + 1)
        assertEquals(58_400_000_000, sizeOf(stream("x", long), null))
        assertEquals(setOf("hi", "en"), audioLanguagesOf(readingOf(stream("x", long), null).text))
        assertEquals("Dune.Part.Two.2024.2160p.REMUX", releaseNameOf(stream("x", long), null))
    }

    @Test
    fun `a cut never splits a character written as two`() {
        val emoji = "💾".repeat(3_000)

        for ((head, tail) in listOf(2_047 to 511, 2_048 to 512, 2_047 to 512, 2_048 to 511)) {
            val piece = cut(emoji, head, tail)
            assertTrue(
                "$head and $tail",
                piece.codePoints().noneMatch { it in Char.MIN_SURROGATE.code..Char.MAX_SURROGATE.code },
            )
        }
    }
}
