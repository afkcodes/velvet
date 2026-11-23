package codes.afk.velvet.feature.setup

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class SetupViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val repository = FakeAddonRepository()
    private val watchlist = FakeWatchlistRepository()
    private val progress = FakeProgressRepository()
    private val viewModel by lazy { SetupViewModel(repository, watchlist, progress) }

    @Test
    fun `starts empty, with the first link marked as AIOStreams and nothing to continue to`() = runTest {
        viewModel.state.test {
            val first = awaitItem()
            assertTrue(first.added.isEmpty())
            assertTrue(first.markAiostreams)
            assertFalse(first.isAdding)
            assertNull(first.problem)
            assertFalse(first.canContinue)
        }
    }

    @Test
    fun `adding an add-on shows progress, then the add-on, and the next link defaults to another add-on`() = runTest {
        repository.addOutcome = Outcome.Success(addon("AIOStreams", isAiostreams = true))
        viewModel.state.test {
            awaitItem()
            viewModel.onAdd("https://example.net/manifest.json")
            val adding = awaitItem()
            assertTrue(adding.isAdding)
            assertFalse(adding.canContinue)
            val done = expectMostRecentItem()
            assertFalse(done.isAdding)
            assertEquals(listOf("AIOStreams"), done.added.map { it.name })
            assertTrue(done.added.single().isAiostreams)
            assertTrue(done.canContinue)
            assertFalse("a second add-on is not AIOStreams by default", done.markAiostreams)
        }
    }

    @Test
    fun `the AIOStreams choice can be switched off and on`() = runTest {
        repository.addOutcome = Outcome.Success(addon("Cinemeta"))
        viewModel.state.test {
            awaitItem()
            viewModel.onToggleAiostreams()
            assertFalse(awaitItem().markAiostreams)
            viewModel.onToggleAiostreams()
            assertTrue(awaitItem().markAiostreams)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an add-on that fails explains why and can be tried again`() = runTest {
        val expected =
            mapOf(
                DomainError.NotAnAddon to SetupProblem.NotAnAddon,
                DomainError.NotFound to SetupProblem.NotAnAddon,
                DomainError.Network to SetupProblem.Unreachable,
                DomainError.Timeout to SetupProblem.Unreachable,
                DomainError.Unauthorized to SetupProblem.Unauthorized,
                DomainError.Http(503) to SetupProblem.ServerError(503),
                DomainError.Parse("not json") to SetupProblem.Unreadable,
                DomainError.Storage to SetupProblem.Storage,
            )
        viewModel.state.test {
            awaitItem()
            expected.forEach { (error, problem) ->
                repository.addOutcome = Outcome.Failure(error)
                viewModel.onAdd("https://example.net/manifest.json")
                val failed = expectMostRecentItem()
                assertEquals("$error", problem, failed.problem)
                assertFalse(failed.isAdding)
                assertTrue(failed.added.isEmpty())
            }
        }
    }

    @Test
    fun `an empty link is a problem without asking the repository`() = runTest {
        viewModel.state.test {
            awaitItem()
            viewModel.onAdd("   ")
            assertEquals(SetupProblem.EmptyLink, awaitItem().problem)
            assertTrue(repository.refreshCalls.isEmpty())
        }
    }

    @Test
    fun `editing the link clears the problem`() = runTest {
        repository.addOutcome = Outcome.Failure(DomainError.NotAnAddon)
        viewModel.state.test {
            awaitItem()
            viewModel.onAdd("nonsense")
            assertEquals(SetupProblem.NotAnAddon, expectMostRecentItem().problem)
            viewModel.onLinkChange()
            assertNull(awaitItem().problem)
        }
    }

    @Test
    fun `add-ons that are already installed are listed`() = runTest {
        repository.install(addon("AIOStreams", isAiostreams = true), addon("Cinemeta"))
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertEquals(listOf("AIOStreams", "Cinemeta"), state.added.map { it.name })
            assertFalse(state.markAiostreams)
            assertTrue(state.canContinue)
        }
    }

    @Test
    fun `after AIOStreams is added the switch is off even before the installed list shows it`() = runTest {
        val installed = MutableStateFlow<List<Addon>>(emptyList())
        val lagging =
            object : AddonRepository by repository {
                override val addons = installed
            }
        repository.addOutcome = Outcome.Success(addon("AIOStreams", isAiostreams = true))
        val laggingModel = SetupViewModel(lagging, watchlist, progress)
        laggingModel.state.test {
            assertTrue(awaitItem().markAiostreams)

            laggingModel.onAdd("https://example.net/manifest.json")
            val justAdded = expectMostRecentItem()
            assertFalse("the list has not caught up yet", justAdded.added.isNotEmpty())
            assertFalse("the switch fell back on while the list lagged", justAdded.markAiostreams)

            installed.value = listOf(addon("AIOStreams", isAiostreams = true))
            assertFalse(expectMostRecentItem().markAiostreams)
        }
    }

    @Test
    fun `a choice is for one add, and the default applies again after it`() = runTest {
        repository.addOutcome = Outcome.Success(addon("Cinemeta"))
        viewModel.state.test {
            assertTrue(awaitItem().markAiostreams)
            viewModel.onToggleAiostreams()
            assertFalse(awaitItem().markAiostreams)

            viewModel.onAdd("https://example.net/manifest.json")

            // No AIOStreams is installed yet, so the next link is still taken to be it.
            assertTrue(expectMostRecentItem().markAiostreams)
        }
    }

    @Test
    fun `with AIOStreams installed the switch starts off and can still be turned on`() = runTest {
        repository.install(addon("AIOStreams", isAiostreams = true))
        viewModel.state.test {
            assertFalse(expectMostRecentItem().markAiostreams)
            viewModel.onToggleAiostreams()
            assertTrue(awaitItem().markAiostreams)
        }
    }

    @Test
    fun `the wall is the posters Velvet already holds, My List first, each once`() = runTest {
        watchlist.add(watchedTitle("tt1"))
        progress.record("tt2", watchedTitle("tt2"), 10.minutes, 100.minutes)
        progress.record("tt1", watchedTitle("tt1"), 95.minutes, 100.minutes)

        viewModel.state.test {
            val wall = expectMostRecentItem().wall

            assertEquals(listOf(watchedTitle("tt1").poster, watchedTitle("tt2").poster), wall)
        }
    }

    @Test
    fun `the first run has no wall`() = runTest {
        viewModel.state.test { assertTrue(expectMostRecentItem().wall.isEmpty()) }
    }

    @Test
    fun `the wall keeps fifteen posters and leaves out titles without one`() {
        val posters = (1..20).map { "p$it" } + listOf(null, "p1")

        assertEquals((1..15).map { "p$it" }, wallOf(posters))
    }
}
