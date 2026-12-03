package codes.afk.velvet.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TmdbTokenTest {
    private val made = "made.upTokenFor.tests"

    @Test
    fun `a pasted token is read, whatever stands around it`() {
        assertEquals(made, TmdbToken.parse(made)?.reveal())
        assertEquals(made, TmdbToken.parse("  $made\n")?.reveal())
        assertEquals(made, TmdbToken.parse("Bearer $made")?.reveal())
    }

    @Test
    fun `what is not a token is refused`() {
        listOf("", "   ", "made", "made.up", "made..tests", "made up.token.here", "a.b.c", "https://x.example/a.b.c")
            .forEach { assertNull(it, TmdbToken.parse(it)) }
    }

    @Test
    fun `the short API key is told apart, and is not a token`() {
        val key = "0123456789abcdef0123456789abcdef"

        assertTrue(TmdbToken.isApiKey(" $key "))
        assertNull(TmdbToken.parse(key))
        assertFalse(TmdbToken.isApiKey(made))
        assertFalse(TmdbToken.isApiKey(key.dropLast(1)))
    }

    @Test
    fun `printing a token shows nothing of it`() {
        val token = TmdbToken.parse(made)

        assertEquals("TmdbToken(redacted)", "$token")
        assertEquals(TmdbToken.parse(made), token)
        assertNotEquals(TmdbToken.parse("other.upTokenFor.tests"), token)
    }
}
