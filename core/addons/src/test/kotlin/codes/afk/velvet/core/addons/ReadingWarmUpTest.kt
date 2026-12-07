package codes.afk.velvet.core.addons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The files whose values reading uses: every pattern and table among them is a part of reading. */
private val ReadingFiles =
    listOf(
        "ReleaseQualityKt",
        "ReleaseTraitsKt",
        "ReleaseFactsKt",
        "CacheSignsKt",
        "AudioLanguagesKt",
        "EditionKt",
        "StreamTextKt",
        "ScreenedKt",
    )

/**
 * Warming reading up builds everything reading builds once, so a title's first read builds nothing: every pattern and
 * table of reading is a part ([ReadingParts]), and after the warm-up every part is built.
 */
class ReadingWarmUpTest {
    private val three = threeAddons(seed = 51, torrentio = 60, comet = 60, stremThru = 60)
    private val aio = aiostreamsAnswer(seed = 52, count = 60)

    @Test
    fun `after warming up, every part of reading is built`() {
        warmUpReading(SdrTelevision)

        val unbuilt = ReadingParts.all.filterNot { it.isInitialized() }
        assertTrue("not built: $unbuilt", unbuilt.isEmpty())
        assertTrue("only ${ReadingParts.all.size} parts", ReadingParts.all.size >= 30)
    }

    @Test
    fun `after warming up, reading and ranking every kind of stream builds nothing`() {
        warmUpReading(Phone)
        val built = ReadingParts.built

        val (answer, details) = aio
        val answers = listOf(answer) + three
        for (viewing in listOf(Viewing(), MeasuredViewing, MeasuredViewing.copy(titleLanguage = "hin"))) {
            val ranked = rankReleases(answers, details, viewing, SdrTelevision)
            summarizeQuality(answers, details, captions = true, SdrTelevision)
            val playing = ranked.first { it.bitrateBps != null }
            lighterRelease(PlayingRelease(playing, checkNotNull(playing.bitrateBps)), answers, details, viewing, Phone)
        }

        assertEquals(built, ReadingParts.built)
    }

    @Test
    fun `no pattern or table of reading is built as its file loads`() {
        warmUpReading(PlaysEverything)

        for (file in ReadingFiles) {
            val type = Class.forName("codes.afk.velvet.core.addons.$file")
            for (field in type.declaredFields.filter { java.lang.reflect.Modifier.isStatic(it.modifiers) }) {
                field.isAccessible = true
                val value = field.get(null)
                assertTrue("$file.${field.name} is built as its file loads", !holdsPattern(value))
            }
        }
    }

    @Test
    fun `a language is made once for its code`() {
        assertSame(SpokenLanguage.of("hin"), SpokenLanguage.of("hin"))
    }

    /** Whether [value] is, or directly holds, a compiled pattern (rather than a part that builds one). */
    private fun holdsPattern(value: Any?): Boolean =
        when (value) {
            is Regex,
            is Screened,
            is java.util.regex.Pattern -> true
            is Pair<*, *> -> holdsPattern(value.first) || holdsPattern(value.second)
            is Iterable<*> -> value.any(::holdsPattern)
            is Map<*, *> -> value.values.any(::holdsPattern)
            else -> false
        }
}
