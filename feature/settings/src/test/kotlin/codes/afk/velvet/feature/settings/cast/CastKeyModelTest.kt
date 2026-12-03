package codes.afk.velvet.feature.settings.cast

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.TmdbKeyAnswer
import codes.afk.velvet.core.data.TmdbKeyRepository
import codes.afk.velvet.core.testing.FakeTmdbKeyRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TOKEN = "made.upTmdb.token"

class CastKeyModelTest {
    private val keys = FakeTmdbKeyRepository()

    private fun model(repository: TmdbKeyRepository = keys) =
        CastKeyModel(repository, CoroutineScope(Dispatchers.Unconfined))

    @Test
    fun `a token TMDB takes turns the cast on`() = runTest {
        val model = model()
        model.state.test {
            assertEquals(CastKeyUi(), awaitItem())
            model.onSaveCastKey(TOKEN)
            assertEquals(CastKeyUi(hasKey = true), expectMostRecentItem())
        }
        assertEquals(listOf(TOKEN), keys.entered)
    }

    @Test
    fun `why a token was not taken is said until the viewer has seen it`() = runTest {
        val model = model()
        model.state.test {
            TmdbKeyAnswer.entries
                .filter { it != TmdbKeyAnswer.Saved }
                .forEach { answer ->
                    keys.answer = answer
                    model.onSaveCastKey(TOKEN)
                    assertEquals(CastKeyUi(problem = answer), expectMostRecentItem())
                }
            model.onCastKeyProblemShown()
            assertEquals(CastKeyUi(), expectMostRecentItem())
        }
    }

    @Test
    fun `a second Save while one is being checked asks nothing`() = runTest {
        val gate = CompletableDeferred<TmdbKeyAnswer>()
        var asked = 0
        val slow =
            object : TmdbKeyRepository by keys {
                override suspend fun set(entered: String): TmdbKeyAnswer {
                    asked++
                    return gate.await()
                }
            }
        val model = model(slow)

        model.state.test {
            model.onSaveCastKey(TOKEN)
            model.onSaveCastKey(TOKEN)
            assertEquals(CastKeyUi(checking = true), expectMostRecentItem())
            gate.complete(TmdbKeyAnswer.Refused)
            assertEquals(CastKeyUi(problem = TmdbKeyAnswer.Refused), expectMostRecentItem())
        }
        assertEquals(1, asked)
    }

    @Test
    fun `removing the token turns the cast off, or says it could not`() = runTest {
        val model = model()
        model.onSaveCastKey(TOKEN)
        model.state.test {
            keys.forgets = Outcome.Failure(DomainError.Storage)
            model.onForgetCastKey()
            assertEquals(CastKeyUi(hasKey = true, problem = TmdbKeyAnswer.NotStored), expectMostRecentItem())
            keys.forgets = Outcome.Success(Unit)
            model.onForgetCastKey()
            assertEquals(CastKeyUi(), expectMostRecentItem())
        }
    }

    @Test
    fun `every answer but Saved has its sentence`() {
        assertEquals(
            listOf(TmdbKeyAnswer.Saved),
            TmdbKeyAnswer.entries.filter { it.sentence == null },
        )
    }
}
