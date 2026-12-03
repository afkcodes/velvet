package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.TmdbToken
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FakeTmdbTokenStore
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOKEN = "made.upTmdb.token"

class TmdbKeyRepositoryTest {
    private val tmdb = FakeTmdbSource()
    private val tokens = FakeTmdbTokenStore()
    private val logger = FakeLogger()
    private val repository = DefaultTmdbKeyRepository(tmdb, tokens, logger)

    @Test
    fun `a token TMDB takes is stored`() = runTest {
        assertFalse(repository.hasKey.first())

        assertEquals(TmdbKeyAnswer.Saved, repository.set(" $TOKEN "))

        assertEquals(TmdbToken.parse(TOKEN), tokens.token.first())
        assertTrue(repository.hasKey.first())
        assertEquals(setOf(TOKEN), tmdb.tokens)
    }

    @Test
    fun `a token TMDB refuses, or cannot be asked about, is not stored`() = runTest {
        tmdb.checks = Outcome.Failure(DomainError.Unauthorized)
        assertEquals(TmdbKeyAnswer.Refused, repository.set(TOKEN))
        tmdb.checks = Outcome.Failure(DomainError.Network)
        assertEquals(TmdbKeyAnswer.Unreachable, repository.set(TOKEN))

        assertNull(tokens.token.first())
    }

    @Test
    fun `what is not a token is refused without asking TMDB, and the short key is named`() = runTest {
        assertEquals(TmdbKeyAnswer.NotAToken, repository.set("hello"))
        assertEquals(TmdbKeyAnswer.ShortKey, repository.set("0123456789abcdef0123456789abcdef"))

        assertEquals(emptyList<String>(), tmdb.calls)
    }

    @Test
    fun `a device that cannot store it says so`() = runTest {
        tokens.failWith = IOException("full")

        assertEquals(TmdbKeyAnswer.NotStored, repository.set(TOKEN))
    }

    @Test
    fun `forgetting takes the token and what TMDB answered`() = runTest {
        repository.set(TOKEN)

        assertEquals(Outcome.Success(Unit), repository.forget())

        assertNull(tokens.token.first())
        assertEquals("forget", tmdb.calls.last())
    }

    @Test
    fun `the token is forgotten even when the answers cannot be`() = runTest {
        repository.set(TOKEN)
        tmdb.forgetFails = IOException("busy")

        assertEquals(Outcome.Success(Unit), repository.forget())

        assertNull(tokens.token.first())
    }

    @Test
    fun `a token that cannot be forgotten stays, with its answers`() = runTest {
        repository.set(TOKEN)
        tokens.failWith = IOException("full")

        assertEquals(Outcome.Failure(DomainError.Storage), repository.forget())

        assertFalse("forget" in tmdb.calls)
    }

    @Test
    fun `nothing of the token is logged`() = runTest {
        repository.set(TOKEN)
        tmdb.forgetFails = IOException(TOKEN)
        repository.forget()

        assertTrue(logger.lines.isNotEmpty())
        assertTrue(logger.lines.none { "upTmdb" in it })
    }
}
