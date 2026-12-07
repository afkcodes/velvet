package codes.afk.velvet.core.addons

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Signs written as alternatives with one pair of bounds around the words side by side find exactly what they found with
 * a pair around each word, alone and in the runs the cache signs' patterns are made of.
 */
class SignAlternativesTest {
    /** How the alternatives were written before: every word with its own bounds. */
    private fun eachWordBounded(signs: Collection<String>): String =
        signs
            .sortedByDescending { it.length }
            .joinToString("|") { sign ->
                val escaped = Regex.escape(sign)
                if (sign.first().isLetter()) """(?<![\p{L}\p{N}])$escaped(?![\p{L}\p{N}])""" else escaped
            }

    /**
     * The places these alternatives stand in the cache signs' patterns: alone, as a run before a tag, as a run alone.
     */
    private val uses: List<(String) -> String> =
        listOf(
            { alternatives -> "(?:$alternatives)" },
            { alternatives -> "(?i:(?:(?:$alternatives) ?){0,6})[\\[(](?i:(?:(?:$alternatives) ?){0,6})TB[\\])]" },
            { alternatives -> "(?:(?:$alternatives) ?){0,6}Torbox(?: ?(?:$alternatives)){0,6}" },
        )

    private val texts =
        adversarialTexts(length = 1_024).values +
            listOf(
                "⚡Ready (TB) ❌ Not Ready (TB) [TB download] [TB+] (Instant TB) ⚡ [TB] Torbox ⚡ ready Torbox",
                "Not Cached Uncached notready not ready not  ready READY ready+ +ready cached⚡ ⚡cached instant",
                "Download downloads redownload [TB  download] [ TB ] (TB)⚡ 🎫🎟⏳⬇❌ + ++",
            )

    @Test
    fun `words sharing their bounds find what words bounded one by one found`() {
        for (signs in listOf(Signs.keys, Signs.keys - "+", Signs.keys.filter { it.first().isLetter() })) {
            for (use in uses) {
                for (options in listOf(emptySet(), setOf(RegexOption.IGNORE_CASE))) {
                    val before = Regex(use(eachWordBounded(signs)), options)
                    val now = Regex(use(alternatives(signs)), options)
                    for (text in texts) {
                        assertEquals(
                            "${now.pattern} in \"$text\"",
                            before.findAll(text).map { it.range to it.value }.toList(),
                            now.findAll(text).map { it.range to it.value }.toList(),
                        )
                    }
                }
            }
        }
    }
}
