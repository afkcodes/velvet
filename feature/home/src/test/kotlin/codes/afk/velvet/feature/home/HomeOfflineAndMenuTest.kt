package codes.afk.velvet.feature.home

import app.cash.turbine.test
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.CatalogRow
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.HomeRows
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.data.toSubject
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.FakeCatalogRepository
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FakeQualityRepository
import codes.afk.velvet.core.testing.FakeReadingWarmUp
import codes.afk.velvet.core.testing.FakeTitleArtRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.metaPreview
import codes.afk.velvet.core.testing.watchedTitle
import codes.afk.velvet.core.ui.ArtworkAnalysis
import codes.afk.velvet.core.ui.toSubject
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Home offline (what it remembers, Retry) and the long-press menu of its cards. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class HomeOfflineAndMenuTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val cinemeta = addon("Cinemeta")
    private val catalogs = FakeCatalogRepository()
    private val progress = FakeProgressRepository()
    private val watchlist = FakeWatchlistRepository()
    private val meta = FakeMetaRepository()
    private val analysis =
        object : ArtworkAnalysis {
            override suspend fun isDarkLogo(url: String): Boolean = false
        }

    private val viewModel by lazy {
        HomeViewModel(
            HomeLayout.Tv,
            FakeAddonRepository(listOf(cinemeta)),
            catalogs,
            FakeTitleArtRepository(),
            progress,
            watchlist,
            TitleDetails(meta, analysis),
            HeroBadges(FakeQualityRepository(), VideoInfoLoader(meta)),
            CardActions(progress, watchlist, meta, FixedClock()),
            FakeReadingWarmUp(),
        )
    }

    private val popularMovies =
        CatalogSource(CatalogKey(cinemeta.key, ContentType.Movie, "top"), "Cinemeta", "Popular movies")

    private fun movies(vararg ids: String) = CatalogRow(popularMovies, ids.map { metaPreview(it) }, canLoadMore = true)

    private fun home(vararg rows: CatalogRow) = HomeRows(rows.toList(), emptyList(), isRefreshing = false)

    private fun HomeUiState.loaded() = content as HomeContent.Loaded

    @Test
    fun `offline with nothing remembered is the offline screen`() = runTest {
        catalogs.rows.value = HomeRows(emptyList(), emptyList(), isRefreshing = false, isOffline = true)
        viewModel.state.test { assertEquals(HomeContent.Offline, expectMostRecentItem().content) }
    }

    @Test
    fun `offline with rows remembered shows them, marked offline`() = runTest {
        catalogs.rows.value =
            HomeRows(listOf(movies("tt1", "tt2")), emptyList(), isRefreshing = false, isOffline = true)
        viewModel.state.test {
            val loaded = expectMostRecentItem().loaded()
            assertTrue(loaded.isOffline)
            assertEquals(listOf("tt1", "tt2"), loaded.rows.single().titles.map { it.id })
        }
    }

    @Test
    fun `offline with only something to continue shows that, marked offline`() = runTest {
        progress.record("tt1", watchedTitle("tt1"), position = 10.minutes, duration = 100.minutes)
        catalogs.rows.value = HomeRows(emptyList(), emptyList(), isRefreshing = false, isOffline = true)
        viewModel.state.test {
            val loaded = expectMostRecentItem().loaded()
            assertTrue(loaded.isOffline)
            assertEquals(1, loaded.continueWatching.size)
        }
    }

    @Test
    fun `back online the rows are not marked offline`() = runTest {
        catalogs.rows.value = HomeRows(listOf(movies("tt1")), emptyList(), isRefreshing = false, isOffline = true)
        viewModel.state.test {
            assertTrue(expectMostRecentItem().loaded().isOffline)

            catalogs.rows.value = home(movies("tt1"))
            assertFalse(expectMostRecentItem().loaded().isOffline)
        }
    }

    @Test
    fun `retry asks the catalogs again`() = runTest {
        catalogs.rows.value = HomeRows(emptyList(), emptyList(), isRefreshing = false, isOffline = true)
        viewModel.state.test {
            expectMostRecentItem()
            val before = catalogs.homeRowsCollections

            viewModel.onRetry()

            assertTrue(catalogs.homeRowsCollections > before)
        }
    }

    @Test
    fun `a row knows its catalog, so see all can open it`() = runTest {
        catalogs.rows.value = home(movies("tt1"))
        viewModel.state.test {
            assertEquals(popularMovies.catalog, expectMostRecentItem().loaded().rows.single().catalog)
        }
    }

    @Test
    fun `long-pressing a continue card opens its menu with Remove from Continue Watching`() = runTest {
        progress.record("tt1", watchedTitle("tt1"), position = 10.minutes, duration = 100.minutes)
        catalogs.rows.value = home(movies("tt2"))
        viewModel.state.test {
            val card = expectMostRecentItem().loaded().continueWatching.single()

            viewModel.menu.open(card.toSubject())

            val menu = expectMostRecentItem().menu!!
            assertEquals("tt1", menu.title.id)
            assertTrue(menu.actions.any { it is CardAction.RemoveFromContinue })
            assertTrue(menu.actions.first() is CardAction.Resume)
            // Its head: the still the card showed, and where the viewer stopped.
            assertEquals(card.artwork, menu.still)
            assertEquals(10.minutes, menu.underWay?.position)
        }
    }

    @Test
    fun `long-pressing a poster opens a menu without Remove from Continue Watching, and an action closes it`() =
        runTest {
            catalogs.rows.value = home(movies("tt1"))
            viewModel.state.test {
                expectMostRecentItem()

                viewModel.menu.open(metaPreview("tt1").toSubject())
                val menu = expectMostRecentItem().menu!!
                assertTrue(menu.actions.none { it is CardAction.RemoveFromContinue })

                viewModel.menu.choose(CardAction.AddToList(menu.title))
                assertNull(expectMostRecentItem().menu)
                assertEquals(listOf("tt1"), watchlist.items.first().map { it.id })
            }
        }

    @Test
    fun `dismissing the menu closes it and changes nothing`() = runTest {
        catalogs.rows.value = home(movies("tt1"))
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.menu.open(metaPreview("tt1").toSubject())
            assertNotNull(expectMostRecentItem().menu)

            viewModel.menu.dismiss()

            assertNull(expectMostRecentItem().menu)
            assertTrue(watchlist.items.first().isEmpty())
        }
    }
}
