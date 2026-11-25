package codes.afk.velvet.feature.setup

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.AddonManifest
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.FakeCatalogRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
    private val catalogs = FakeCatalogRepository()
    private val viewModel by lazy { SetupViewModel(repository, catalogs, watchlist, progress) }

    @Test
    fun `starts empty, with no choice made about AIOStreams and nothing to continue to`() = runTest {
        viewModel.state.test {
            val first = awaitItem()
            assertTrue(first.added.isEmpty())
            assertFalse(first.markAiostreams)
            assertFalse(first.isAdding)
            assertNull(first.problem)
            assertFalse(first.canContinue)
        }
    }

    @Test
    fun `adding an add-on shows progress, then the add-on, and leaves the AIOStreams decision to its manifest`() =
        runTest {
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
                assertFalse(done.markAiostreams)
                assertEquals(
                    "no choice was made, so the manifest decides",
                    listOf<Boolean?>(null),
                    repository.addRequests,
                )
            }
        }

    @Test
    fun `the AIOStreams choice can be switched on and off`() = runTest {
        repository.addOutcome = Outcome.Success(addon("Cinemeta"))
        viewModel.state.test {
            awaitItem()
            viewModel.onToggleAiostreams()
            assertTrue(awaitItem().markAiostreams)
            viewModel.onToggleAiostreams()
            assertFalse(awaitItem().markAiostreams)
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
    fun `a choice made on the switch is passed on and is for one add only`() = runTest {
        repository.addOutcome = Outcome.Success(addon("Cinemeta"))
        viewModel.state.test {
            assertFalse(awaitItem().markAiostreams)
            viewModel.onToggleAiostreams()
            assertTrue(awaitItem().markAiostreams)

            viewModel.onAdd("https://example.net/manifest.json")
            assertFalse(expectMostRecentItem().markAiostreams)

            viewModel.onAdd("https://example.net/manifest.json")
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf<Boolean?>(true, null), repository.addRequests)
    }

    @Test
    fun `an add-on that offers streams for both kinds of title says so, and one with only catalogs and details too`() {
        assertEquals(AddedOffer.FilmsAndShows, manifest("stream", movie = true, series = true).addedOffer())
        assertEquals(AddedOffer.Shows, manifest("stream", series = true).addedOffer())
        assertEquals(AddedOffer.Films, manifest("stream", movie = true).addedOffer())
        assertEquals(AddedOffer.Nothing, manifest("stream").addedOffer())
        assertEquals(AddedOffer.CatalogsAndDetails, manifest("catalog", "meta", movie = true).addedOffer())
        assertEquals(AddedOffer.Nothing, manifest("catalog", movie = true).addedOffer())
        assertEquals(AddedOffer.Nothing, manifest("subtitles", movie = true).addedOffer())
    }

    @Test
    fun `the installed list says what each add-on offers`() = runTest {
        repository.install(
            addon("Torrentio", manifest = manifest("stream", movie = true, series = true)),
            addon("Shows", manifest = manifest("stream", series = true)),
        )
        viewModel.state.test {
            assertEquals(
                listOf(AddedOffer.FilmsAndShows, AddedOffer.Shows),
                expectMostRecentItem().added.map { it.offers },
            )
        }
    }

    private fun manifest(vararg kinds: String, movie: Boolean = false, series: Boolean = false): AddonManifest =
        codes.afk.velvet.core.testing.manifest(
            resources = kinds.map { ResourceKind.valueOf(it.replaceFirstChar(Char::uppercase)) },
            types = listOfNotNull(ContentType.Movie.takeIf { movie }, ContentType.Series.takeIf { series }),
        )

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
    fun `the wall takes the library's posters first, then the cached catalogs', each once, repeated to fill`() =
        runTest {
            watchlist.add(watchedTitle("tt1"))
            progress.record("tt2", watchedTitle("tt2"), 10.minutes, 100.minutes)
            progress.record("tt1", watchedTitle("tt1"), 95.minutes, 100.minutes)
            catalogs.cached.value = listOf("c1", watchedTitle("tt2").poster!!, "c2")

            viewModel.state.test {
                val wall = expectMostRecentItem().wall

                assertEquals(WALL_POSTERS, wall.size)
                assertEquals(
                    listOf(watchedTitle("tt1").poster, watchedTitle("tt2").poster, "c1", "c2"),
                    wall.distinct(),
                )
            }
        }

    @Test
    fun `with enough different posters the wall is the first fifteen, library before cache`() = runTest {
        watchlist.add(watchedTitle("tt1"))
        catalogs.cached.value = (1..30).map { "c$it" }

        viewModel.state.test {
            val wall = expectMostRecentItem().wall

            assertEquals(listOf(watchedTitle("tt1").poster) + (1..14).map { "c$it" }, wall)
        }
    }

    @Test
    fun `cached posters alone fill the wall on a fresh install with add-ons`() = runTest {
        catalogs.cached.value = listOf("c1", "c2", "c3")

        viewModel.state.test {
            val wall = expectMostRecentItem().wall

            assertEquals(WALL_POSTERS, wall.size)
            assertEquals(listOf("c1", "c2", "c3"), wall.distinct())
        }
    }

    @Test
    fun `an add-on added asks for its first page once, and a failure to add asks for none`() = runTest {
        val added = addon("Cinemeta")
        repository.addOutcome = Outcome.Success(added)
        viewModel.state.test {
            awaitItem()
            viewModel.onAdd("https://example.net/manifest.json")
            assertTrue(expectMostRecentItem().problem == null)
            repository.addOutcome = Outcome.Failure(DomainError.Network)
            viewModel.onAdd("https://example.net/manifest.json")
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(added.key), catalogs.cacheFirstPageRequests)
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

    @Test
    fun `fifteen or more different posters fill the wall as they are, and none leaves it empty`() {
        val fifteen = (1..15).map { "p$it" }

        assertEquals(fifteen, filledWall(fifteen))
        assertEquals(emptyList<String>(), filledWall(emptyList()))
    }

    @Test
    fun `fewer posters are repeated to fill the wall, evenly, in the same order every time`() {
        listOf(1, 2, 3, 5, 14).forEach { count ->
            val posters = (1..count).map { "p$it" }
            val wall = filledWall(posters)

            assertEquals("$count posters", WALL_POSTERS, wall.size)
            assertEquals("$count posters, all shown", posters, wall.distinct().sortedBy { it.drop(1).toInt() })
            assertEquals("$count posters, deterministic", wall, filledWall(posters))
            val uses = wall.groupingBy { it }.eachCount().values
            assertTrue("$count posters, used evenly: $uses", uses.max() - uses.min() <= 1)
        }
    }

    @Test
    fun `a poster is never beside or under itself while there are two or more`() {
        (2..14).forEach { count ->
            val wall = filledWall((1..count).map { "p$it" })
            wall.forEachIndexed { slot, poster ->
                if (slot % WALL_COLUMNS != 0)
                    assertNotEquals("$count posters, slot $slot beside", wall[slot - 1], poster)
                if (slot >= WALL_COLUMNS)
                    assertNotEquals("$count posters, slot $slot under", wall[slot - WALL_COLUMNS], poster)
            }
        }
    }

    @Test
    fun `one poster fills every slot`() {
        assertEquals(List(WALL_POSTERS) { "p1" }, filledWall(listOf("p1")))
    }
}
