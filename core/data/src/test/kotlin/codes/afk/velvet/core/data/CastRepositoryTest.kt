package codes.afk.velvet.core.data

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Person
import codes.afk.velvet.core.model.PersonTitle
import codes.afk.velvet.core.model.TmdbToken
import codes.afk.velvet.core.network.TmdbCredit
import codes.afk.velvet.core.network.TmdbKind
import codes.afk.velvet.core.network.TmdbPerson
import codes.afk.velvet.core.network.TmdbTitle
import codes.afk.velvet.core.testing.FakeTmdbTokenStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOKEN = "made.upTmdb.token"

class CastRepositoryTest {
    private val tmdb = FakeTmdbSource()
    private val tokens = FakeTmdbTokenStore(TmdbToken.parse(TOKEN))
    private val repository = DefaultCastRepository(tmdb, tokens)

    private val lead = TmdbCredit(1, "First Actor", "The Lead", "https://image.tmdb.org/t/p/w185/one.jpg")

    @Test
    fun `a movie's cast is found by its IMDb id and asked for by TMDB's`() = runTest {
        tmdb.finds = Outcome.Success(11)
        tmdb.casts = Outcome.Success(listOf(lead))

        assertEquals(
            Outcome.Success(listOf(CastMember(1, "First Actor", "The Lead", lead.photo))),
            repository.cast(ContentType.Movie, "tt1"),
        )
        assertEquals(listOf("find Movie tt1", "cast Movie 11"), tmdb.calls)
        assertEquals(setOf(TOKEN), tmdb.tokens)
    }

    @Test
    fun `a series has the cast of all of it, and an episode its own`() = runTest {
        tmdb.finds = Outcome.Success(22)

        repository.cast(ContentType.Series, "tt2")
        repository.videoCast(ContentType.Series, "tt2:1:3")
        repository.videoCast(ContentType.Movie, "tt1")

        assertEquals(
            listOf(
                "find Series tt2",
                "cast Series 22",
                "find Series tt2",
                "episode 22 1 3",
                "find Movie tt1",
                "cast Movie 22",
            ),
            tmdb.calls,
        )
    }

    @Test
    fun `a title TMDB does not know has nobody in it`() = runTest {
        assertEquals(Outcome.Success(emptyList<CastMember>()), repository.cast(ContentType.Movie, "tt404"))
    }

    @Test
    fun `a title of another kind is not asked about`() = runTest {
        assertEquals(Outcome.Success(emptyList<CastMember>()), repository.cast(ContentType("channel"), "tt1"))
        assertEquals(emptyList<String>(), tmdb.calls)
    }

    @Test
    fun `a failure is passed on`() = runTest {
        tmdb.finds = Outcome.Success(11)
        tmdb.casts = Outcome.Failure(DomainError.Timeout)

        assertEquals(Outcome.Failure(DomainError.Timeout), repository.cast(ContentType.Movie, "tt1"))
    }

    @Test
    fun `without a token nothing is asked`() = runTest {
        tokens.set(null)
        val title = PersonTitle(5, ContentType.Movie, "A Film", 1999, null)

        assertEquals(Outcome.Success(emptyList<CastMember>()), repository.cast(ContentType.Movie, "tt1"))
        assertEquals(Outcome.Success(emptyList<CastMember>()), repository.videoCast(ContentType.Series, "tt2:1:3"))
        assertEquals(Outcome.Failure(DomainError.Unauthorized), repository.person(1))
        assertEquals(Outcome.Failure(DomainError.Unauthorized), repository.titleId(title))
        assertEquals(emptyList<String>(), tmdb.calls)
    }

    @Test
    fun `there is a cast to show while there is a token`() = runTest {
        repository.available.test {
            assertTrue(awaitItem())
            tokens.set(null)
            assertFalse(awaitItem())
            tokens.set(TmdbToken.parse(TOKEN))
            assertTrue(awaitItem())
        }
    }

    @Test
    fun `a person comes with what they were in, as movies and series`() = runTest {
        tmdb.people =
            Outcome.Success(
                TmdbPerson(
                    1,
                    "First Actor",
                    "Born somewhere.",
                    null,
                    listOf(
                        TmdbTitle(6, TmdbKind.Series, "Big Show", 2020, "https://image.tmdb.org/t/p/w342/six.jpg"),
                        TmdbTitle(5, TmdbKind.Movie, "A Film", null, null),
                    ),
                )
            )

        assertEquals(
            Outcome.Success(
                Person(
                    1,
                    "First Actor",
                    "Born somewhere.",
                    null,
                    listOf(
                        PersonTitle(6, ContentType.Series, "Big Show", 2020, "https://image.tmdb.org/t/p/w342/six.jpg"),
                        PersonTitle(5, ContentType.Movie, "A Film", null, null),
                    ),
                )
            ),
            repository.person(1),
        )
    }

    @Test
    fun `a title's IMDb id is asked for only when it is opened, and a title may have none`() = runTest {
        val title = PersonTitle(6, ContentType.Series, "Big Show", 2020, null)
        tmdb.imdbIds = Outcome.Success("tt6")

        assertEquals(Outcome.Success("tt6"), repository.titleId(title))
        tmdb.imdbIds = Outcome.Failure(DomainError.NotFound)
        assertEquals(Outcome.Failure(DomainError.NotFound), repository.titleId(title))
        assertEquals(listOf("imdb Series 6", "imdb Series 6"), tmdb.calls)
    }
}
