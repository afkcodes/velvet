package codes.afk.velvet.feature.home

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.CatalogInfo
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.toSubject
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.FakeCatalogRepository
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FakeTitleArtRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.metaPreview
import codes.afk.velvet.feature.home.seeall.PREFETCH_TITLES
import codes.afk.velvet.feature.home.seeall.SeeAllContent
import codes.afk.velvet.feature.home.seeall.SeeAllRequest
import codes.afk.velvet.feature.home.seeall.SeeAllUiState
import codes.afk.velvet.feature.home.seeall.SeeAllViewModel
import codes.afk.velvet.feature.home.seeall.nearsEnd
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class SeeAllViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val catalog = CatalogKey(addon("Cinemeta").key, ContentType.Movie, "top")
    private val catalogs = FakeCatalogRepository()
    private val progress = FakeProgressRepository()
    private val watchlist = FakeWatchlistRepository()

    private fun info(
        genres: List<String> = listOf("Action", "Drama"),
        required: Boolean = false,
        pages: Boolean = true,
    ) = CatalogInfo(CatalogSource(catalog, "Cinemeta", "Popular"), genres, required, pages)

    private fun page(vararg ids: String): Outcome<List<MetaPreview>> = Outcome.Success(ids.map { metaPreview(it) })

    private fun viewModel(genre: String? = null) =
        SeeAllViewModel(
            SeeAllRequest(catalog, genre),
            catalogs,
            FakeTitleArtRepository(),
            CardActions(progress, watchlist, FakeMetaRepository(), FixedClock()),
        )

    private fun SeeAllUiState.loaded() = content as SeeAllContent.Loaded

    @Test
    fun `the first page of all the catalog is asked for at once, with its heading and genres`() = runTest {
        catalogs.infos[catalog] = info()
        catalogs.respondPage(catalog, null, 0, page("tt1", "tt2"))

        viewModel().state.test {
            val state = expectMostRecentItem()
            assertEquals("Popular Movies", state.heading)
            assertEquals("Cinemeta", state.source)
            assertEquals(listOf("Action", "Drama"), state.genres.toList())
            assertNull(state.genre)
            assertEquals(listOf("tt1", "tt2"), state.loaded().titles.map { it.id })
            assertTrue(state.loaded().canLoadMore)
        }
    }

    @Test
    fun `a catalog opened on a genre it offers starts on that genre, and on all of it otherwise`() = runTest {
        catalogs.infos[catalog] = info()
        catalogs.respondPage(catalog, "Drama", 0, page("tt3"))
        catalogs.respondPage(catalog, null, 0, page("tt1"))

        viewModel(genre = "drama").state.test {
            val state = expectMostRecentItem()
            assertEquals("Drama", state.genre)
            assertEquals(listOf("tt3"), state.loaded().titles.map { it.id })
        }
        viewModel(genre = "Western").state.test { assertEquals(null, expectMostRecentItem().genre) }
    }

    @Test
    fun `a catalog that is gone says so`() = runTest {
        viewModel().state.test { assertEquals(SeeAllContent.Gone, expectMostRecentItem().content) }
    }

    @Test
    fun `choosing a genre starts the grid again with that genre, and All goes back`() = runTest {
        catalogs.infos[catalog] = info()
        catalogs.respondPage(catalog, null, 0, page("tt1"))
        catalogs.respondPage(catalog, "Drama", 0, page("tt7", "tt8"))
        val model = viewModel()

        model.state.test {
            expectMostRecentItem()

            model.onSelectGenre("Drama")
            val drama = expectMostRecentItem()
            assertEquals("Drama", drama.genre)
            assertEquals(listOf("tt7", "tt8"), drama.loaded().titles.map { it.id })

            model.onSelectGenre(null)
            assertEquals(listOf("tt1"), expectMostRecentItem().loaded().titles.map { it.id })
        }
    }

    @Test
    fun `a genre the add-on does not offer is ignored`() = runTest {
        catalogs.infos[catalog] = info()
        catalogs.respondPage(catalog, null, 0, page("tt1"))
        val model = viewModel()

        model.state.test {
            expectMostRecentItem()
            model.onSelectGenre("Western")

            assertNull(model.state.value.genre)
        }
    }

    @Test
    fun `a catalog that needs a genre starts on its first, and has no All`() = runTest {
        catalogs.infos[catalog] = info(genres = listOf("Comedy", "Drama"), required = true)
        catalogs.respondPage(catalog, "Comedy", 0, page("tt3"))
        val model = viewModel()

        model.state.test {
            val state = expectMostRecentItem()
            assertEquals("Comedy", state.genre)
            assertTrue(state.genreRequired)

            model.onSelectGenre(null)
            assertEquals("Comedy", model.state.value.genre)
        }
    }

    @Test
    fun `near the end the next page is fetched, after as many titles as were counted, and it joins the grid`() =
        runTest {
            catalogs.infos[catalog] = info()
            val first = (1..20).map { "tt$it" }
            catalogs.respondPage(catalog, null, 0, page(*first.toTypedArray()))
            catalogs.respondPage(catalog, null, 20, page("tt21", "tt22"))
            val model = viewModel()

            model.state.test {
                expectMostRecentItem()

                model.onVisible(3)
                assertEquals(1, catalogs.pageRequests.size)

                model.onVisible(19)
                val grown = expectMostRecentItem().loaded()
                assertEquals(22, grown.titles.size)
                assertEquals(listOf(Triple(catalog, null, 0), Triple(catalog, null, 20)), catalogs.pageRequests)
            }
        }

    @Test
    fun `an empty page is the end of the catalog and nothing more is asked for`() = runTest {
        catalogs.infos[catalog] = info()
        catalogs.respondPage(catalog, null, 0, page("tt1", "tt2"))
        val model = viewModel()

        model.state.test {
            expectMostRecentItem()
            model.onVisible(1)

            assertFalse(expectMostRecentItem().loaded().canLoadMore)
            model.onVisible(1)
            assertEquals(2, catalogs.pageRequests.size)
        }
    }

    @Test
    fun `a page that gives nothing new is the end too`() = runTest {
        catalogs.infos[catalog] = info()
        catalogs.respondPage(catalog, null, 0, page("tt1", "tt2"))
        catalogs.respondPage(catalog, null, 2, page("tt1", "tt2"))
        val model = viewModel()

        model.state.test {
            expectMostRecentItem()
            model.onVisible(1)

            assertFalse(expectMostRecentItem().loaded().canLoadMore)
        }
    }

    @Test
    fun `a catalog that does not page has one page and never loads more`() = runTest {
        catalogs.infos[catalog] = info(pages = false)
        catalogs.respondPage(catalog, null, 0, page("tt1", "tt2"))
        val model = viewModel()

        model.state.test {
            assertFalse(expectMostRecentItem().loaded().canLoadMore)
            model.onVisible(1)
            assertEquals(1, catalogs.pageRequests.size)
        }
    }

    @Test
    fun `a first page that does not come is a failure, and retry asks again`() = runTest {
        catalogs.infos[catalog] = info()
        catalogs.respondPage(catalog, null, 0, Outcome.Failure(DomainError.Network))
        val model = viewModel()

        model.state.test {
            assertEquals(SeeAllContent.Failed, expectMostRecentItem().content)

            catalogs.respondPage(catalog, null, 0, page("tt1"))
            model.onRetry()

            assertEquals(listOf("tt1"), expectMostRecentItem().loaded().titles.map { it.id })
        }
    }

    @Test
    fun `a next page that does not come keeps what is shown and retry asks for it again`() = runTest {
        catalogs.infos[catalog] = info()
        catalogs.respondPage(catalog, null, 0, page("tt1", "tt2"))
        catalogs.respondPage(catalog, null, 2, Outcome.Failure(DomainError.Timeout))
        val model = viewModel()

        model.state.test {
            expectMostRecentItem()
            model.onVisible(1)
            val failed = expectMostRecentItem().loaded()
            assertTrue(failed.moreFailed)
            assertEquals(2, failed.titles.size)

            // No other page is fetched while it is waiting for Retry.
            model.onVisible(1)
            assertEquals(2, catalogs.pageRequests.size)

            catalogs.respondPage(catalog, null, 2, page("tt3"))
            model.onRetry()
            assertEquals(listOf("tt1", "tt2", "tt3"), expectMostRecentItem().loaded().titles.map { it.id })
        }
    }

    @Test
    fun `a genre with no titles is empty`() = runTest {
        catalogs.infos[catalog] = info()
        catalogs.respondPage(catalog, null, 0, page("tt1"))
        val model = viewModel()

        model.state.test {
            expectMostRecentItem()
            model.onSelectGenre("Drama")

            assertEquals(SeeAllContent.Empty, expectMostRecentItem().content)
        }
    }

    @Test
    fun `long-pressing a title opens its menu, and choosing an edit closes it and does it`() = runTest {
        catalogs.infos[catalog] = info()
        catalogs.respondPage(catalog, null, 0, page("tt1"))
        val model = viewModel()

        model.state.test {
            expectMostRecentItem()
            model.menu.open(metaPreview("tt1").toSubject())
            val menu = expectMostRecentItem().menu!!
            assertEquals("tt1", menu.title.id)

            model.menu.choose(CardAction.AddToList(menu.title))

            assertNull(expectMostRecentItem().menu)
            assertEquals(listOf("tt1"), watchlist.items.first().map { it.id })
        }
    }

    @Test
    fun `the grid asks for more when it shows one of its last titles`() {
        assertFalse(nearsEnd(0, 0))
        assertFalse(nearsEnd(10, 100))
        assertTrue(nearsEnd(100 - PREFETCH_TITLES, 100))
        assertTrue(nearsEnd(99, 100))
    }
}
