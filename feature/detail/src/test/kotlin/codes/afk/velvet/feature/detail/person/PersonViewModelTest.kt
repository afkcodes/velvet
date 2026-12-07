package codes.afk.velvet.feature.detail.person

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.testing.FakeCastRepository
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.person
import codes.afk.velvet.core.testing.personTitle
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every state is seen, none is conflated away
class PersonViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val casts = FakeCastRepository()
    private val film = personTitle(5).copy(poster = "https://img.example.net/five.jpg")
    private val show = personTitle(6, type = ContentType.Series)

    private fun viewModel(photo: String? = "https://img.example.net/small.jpg") =
        PersonViewModel(PersonRequest(7, "Ines Calder", photo), casts)

    private fun known() {
        casts.people[7] = Outcome.Success(person(7, "Ines Calder", listOf(film, show)))
    }

    @Test
    fun `the name and picture the cast showed are there at once, and the rest when it comes`() = runTest {
        known()
        casts.hold()

        viewModel().state.test {
            val first = awaitItem()
            assertEquals("Ines Calder" to "https://img.example.net/small.jpg", first.name to first.photo)
            assertEquals(PersonContent.Loading, first.content)
            casts.release()
            val loaded = awaitItem()
            assertEquals(
                PersonContent.Loaded("Ines Calder was born somewhere.", persistentListOf(film, show)),
                loaded.content,
            )
            assertEquals("https://img.example.net/small.jpg", loaded.photo)
        }
        assertEquals(listOf("person 7"), casts.asked)
    }

    @Test
    fun `their larger picture takes the place of the small one`() {
        casts.people[7] = Outcome.Success(person(7).copy(photo = "https://img.example.net/large.jpg"))

        assertEquals("https://img.example.net/large.jpg", viewModel().state.value.photo)
    }

    @Test
    fun `a person who cannot be looked up is asked for again`() {
        casts.people[7] = Outcome.Failure(DomainError.Network)
        val model = viewModel()
        assertEquals(PersonContent.Failed(), model.state.value.content)

        known()
        model.onRetry()

        assertEquals(2, (model.state.value.content as PersonContent.Loaded).titles.size)
        assertEquals(listOf("person 7", "person 7"), casts.asked)
    }

    @Test
    fun `a token TMDB no longer takes is said`() {
        casts.people[7] = Outcome.Failure(DomainError.Unauthorized)

        assertEquals(PersonContent.Failed(refused = true), viewModel().state.value.content)
    }

    @Test
    fun `a tapped title opens by its IMDb id, with the poster tapped, once`() {
        known()
        casts.titleIds[5] = Outcome.Success("tt5")
        val model = viewModel()
        casts.hold()

        model.onOpen(film)
        assertEquals(film, model.state.value.opening)
        casts.release()

        assertEquals(OpenTitle(ContentType.Movie, "tt5", film.poster, film.key), model.state.value.open)
        assertNull(model.state.value.opening)
        model.onOpened()
        assertNull(model.state.value.open)
        assertEquals(listOf("person 7", "title 5"), casts.asked)
    }

    @Test
    fun `no title's id is asked for until it is tapped`() {
        known()
        viewModel()

        assertEquals(listOf("person 7"), casts.asked)
    }

    @Test
    fun `a second tap takes the first one's place`() {
        known()
        casts.titleIds[5] = Outcome.Success("tt5")
        casts.titleIds[6] = Outcome.Success("tt6")
        val model = viewModel()
        casts.hold()

        model.onOpen(film)
        model.onOpen(show)
        casts.release()

        assertEquals(OpenTitle(ContentType.Series, "tt6", null, show.key), model.state.value.open)
    }

    @Test
    fun `a title that is not on IMDb, or cannot be looked up, says so and opens nothing`() {
        known()
        val model = viewModel()

        model.onOpen(film)
        assertEquals(PersonProblem.NotOnImdb, model.state.value.problem)
        casts.titleIds[5] = Outcome.Failure(DomainError.Timeout)
        model.onOpen(film)
        assertEquals(PersonProblem.CouldNotOpen, model.state.value.problem)
        assertNull(model.state.value.open)

        model.onProblemShown()
        assertNull(model.state.value.problem)
    }
}
