package codes.afk.velvet.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DidYouMeanTest {
    private val known = listOf("Dune: Prophecy", "Dune", "Severance", "The Bear")

    @Test
    fun `a typo in a known title finds the title first, then the query without its last word`() {
        assertEquals(listOf("dune: prophecy", "dune"), didYouMean("dune prophcy", known))
    }

    @Test
    fun `two letters swapped is one slip`() {
        assertEquals(listOf("dune"), didYouMean("dnue", known))
    }

    @Test
    fun `a missing or extra letter is one slip`() {
        assertEquals("severance", didYouMean("severnce", known).first())
        assertEquals("severance", didYouMean("severancee", known).first())
    }

    @Test
    fun `the nearest title wins, and of equals the one listed first`() {
        assertEquals("the bear", didYouMean("the beer", listOf("The Bear", "The Beet")).first())
        assertEquals("the beet", didYouMean("the beer", listOf("The Beet", "The Bear")).first())
    }

    @Test
    fun `the longest start of the query that a known title begins with is offered`() {
        assertEquals(listOf("dune: part two"), didYouMean("dunefoo", listOf("Dune: Part Two", "Severance")))
    }

    @Test
    fun `a query that is already a known title is not offered back`() {
        assertEquals(emptyList<String>(), didYouMean("dune", listOf("Dune")))
    }

    @Test
    fun `at most three alternatives, none repeated`() {
        val many = didYouMean("dune prophcy extra", listOf("dune prophcy extre", "Dune Prophecy Extra", "dune"))

        assertTrue(many.size <= MAX_SUGGESTIONS)
        assertEquals(many.distinct(), many)
    }

    @Test
    fun `short queries are not guessed at, and nothing known gives only the shortened query`() {
        assertEquals(emptyList<String>(), didYouMean("du", known))
        assertEquals(listOf("zzzz"), didYouMean("zzzz qqqq", emptyList()))
        assertEquals(emptyList<String>(), didYouMean("zzzzz", emptyList()))
        assertEquals(emptyList<String>(), didYouMean("   ", known))
    }

    @Test
    fun `suggestions are lower case and trimmed`() {
        assertEquals(listOf("severance"), didYouMean("  SEVERENCE ", listOf("  Severance")))
    }

    @Test
    fun `edit distance counts a swap of neighbours as one`() {
        assertEquals(1, editDistance("dune", "dnue"))
        assertEquals(2, editDistance("dune", "dnua"))
        assertEquals(3, editDistance("", "abc"))
        assertEquals(0, editDistance("same", "same"))
    }
}
