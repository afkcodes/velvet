package codes.afk.velvet.feature.detail

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.testing.castMember
import codes.afk.velvet.core.testing.metaDetail
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The cast on a title's page: there with a token, kept a place while it is looked up, and gone without. */
class DetailCastViewModelTest : DetailViewModelTestBase() {
    private val people = listOf(castMember(1), castMember(2))

    @Test
    fun `without a token nobody is asked about and there is no cast`() = runTest {
        showing(metaDetail("tt1", "Dune"))
        casts.casts["tt1"] = Outcome.Success(people)

        viewModel().state.test { assertNull(page().cast) }

        assertEquals(emptyList<String>(), casts.asked)
    }

    @Test
    fun `the row keeps its place while the cast is looked up, and then has the people`() = runTest {
        showing(metaDetail("tt1", "Dune"))
        casts.setKey(true)
        casts.casts["tt1"] = Outcome.Success(people)
        casts.hold()

        viewModel().state.test {
            assertEquals(CastUi.Loading, page().cast)
            casts.release()
            assertEquals(CastUi.People(persistentListOf(people[0], people[1])), page().cast)
        }
        assertEquals(listOf("cast tt1"), casts.asked)
    }

    @Test
    fun `who stars in it steps aside for the cast's row, and only for it`() = runTest {
        showing(metaDetail("tt1", "Dune").copy(cast = listOf("An Actor"), directors = listOf("A Director")))
        casts.casts["tt1"] = Outcome.Success(people)
        fun DetailUiState.Loaded.labels() = about.facts.map { it.label }

        viewModel().state.test {
            assertEquals(listOf("Director", "Starring"), page().labels())
            casts.hold()
            casts.setKey(true)
            assertEquals(listOf("Director"), page().labels())
            casts.release()
            assertEquals(listOf("Director"), page().labels())
            casts.setKey(false)
            assertEquals(listOf("Director", "Starring"), page().labels())
        }
    }

    @Test
    fun `when the cast can't be had the page says who stars in it again`() = runTest {
        showing(metaDetail("tt1", "Dune").copy(cast = listOf("An Actor")))
        casts.setKey(true)
        casts.casts["tt1"] = Outcome.Failure(DomainError.Network)

        viewModel().state.test { assertEquals(listOf("Starring"), page().about.facts.map { it.label }) }
    }

    @Test
    fun `a series has its own cast`() = runTest {
        showing(metaDetail("tt5", "Severance", ContentType.Series))
        casts.setKey(true)
        casts.casts["tt5"] = Outcome.Success(people)

        viewModel(ContentType.Series, "tt5").state.test {
            assertEquals(2, (page().cast as CastUi.People).members.size)
        }
    }

    @Test
    fun `nobody listed, or no answer, leaves no row`() = runTest {
        showing(metaDetail("tt1", "Dune"))
        casts.setKey(true)
        viewModel().state.test { assertNull(page().cast) }

        casts.casts["tt1"] = Outcome.Failure(DomainError.Network)
        viewModel().state.test { assertNull(page().cast) }
    }

    @Test
    fun `a token given while the page is open brings the cast, and one taken away takes it`() = runTest {
        showing(metaDetail("tt1", "Dune"))
        casts.casts["tt1"] = Outcome.Success(people)

        viewModel().state.test {
            assertNull(page().cast)
            casts.setKey(true)
            assertEquals(2, (page().cast as CastUi.People).members.size)
            casts.setKey(false)
            assertNull(page().cast)
        }
    }
}
