package codes.afk.velvet.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Every character is one wide here, and a line holds ten of them. */
class WholeWordsTest {
    private fun String.onLinesOfTen() = wholeWords(10f) { it.length.toFloat() }

    @Test
    fun `words that fit a line are left as they are, however many there are`() {
        listOf("Ines Calder", "Sister Agnes of the Lower Light", "", "Ten chars.", "Ada  Mbeki").forEach {
            assertEquals(it, it.onLinesOfTen())
        }
    }

    @Test
    fun `a word too long for a line ends with an ellipsis, and the others stay`() {
        assertEquals("Featherst\u2026", "Featherstonehaugh".onLinesOfTen())
        assertEquals("Bartholom\u2026 Feathers", "Bartholomew Feathers".onLinesOfTen())
        assertEquals("Old Featherst\u2026 Pike", "Old Featherstonehaugh Pike".onLinesOfTen())
    }

    @Test
    fun `a word that can break at its hyphen is not cut`() {
        assertEquals("Elizabeth-Winstead", "Elizabeth-Winstead".onLinesOfTen())
    }

    @Test
    fun `a line that holds nothing still says there is more`() {
        assertEquals("\u2026", "Calder".wholeWords(1f) { it.length.toFloat() })
    }

    @Test
    fun `a character written as two is never halved`() {
        val word = "abcdefgh\uD83C\uDFAC\uD83C\uDFAC"
        assertEquals("abcdefgh\u2026", word.onLinesOfTen())
    }
}
