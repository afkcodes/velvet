package codes.afk.velvet.feature.home

import app.cash.turbine.test
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.CatalogRow
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.HomeRows
import codes.afk.velvet.core.data.VideoInfoLoader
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
import codes.afk.velvet.core.testing.catalogDefinition
import codes.afk.velvet.core.testing.manifest
import codes.afk.velvet.core.testing.metaPreview
import codes.afk.velvet.core.ui.ArtworkAnalysis
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Once Home has something to show, reading streams is warmed up behind it, so the first title opened is quick. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class HomeReadingWarmUpTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val cinemeta = addon("Cinemeta", manifest("Cinemeta", catalogs = listOf(catalogDefinition())))
    private val addons = FakeAddonRepository(listOf(cinemeta))
    private val catalogs = FakeCatalogRepository()
    private val progress = FakeProgressRepository()
    private val watchlist = FakeWatchlistRepository()
    private val meta = FakeMetaRepository()
    private val warmUp = FakeReadingWarmUp()
    private val analysis =
        object : ArtworkAnalysis {
            override suspend fun isDarkLogo(url: String): Boolean = false
        }

    private val viewModel by lazy {
        HomeViewModel(
            HomeLayout.Tv,
            addons,
            catalogs,
            FakeTitleArtRepository(),
            progress,
            watchlist,
            TitleDetails(meta, analysis),
            HeroBadges(FakeQualityRepository(), VideoInfoLoader(meta)),
            CardActions(progress, watchlist, meta, FixedClock()),
            warmUp,
        )
    }

    private val popularMovies =
        CatalogSource(CatalogKey(cinemeta.key, ContentType.Movie, "top"), "Cinemeta", "Popular movies")

    @Test
    fun `reading is warmed up once Home shows its rows, and not while they are still coming`() = runTest {
        catalogs.rows.value = HomeRows(emptyList(), emptyList(), true)
        viewModel.state.test {
            assertEquals(HomeContent.Loading, expectMostRecentItem().content)
            assertEquals(0, warmUp.asked)

            catalogs.rows.value =
                HomeRows(listOf(CatalogRow(popularMovies, listOf(metaPreview("tt1")), false)), emptyList(), false)
            assertTrue(expectMostRecentItem().content is HomeContent.Loaded)
            assertTrue(warmUp.asked > 0)
        }
    }

    @Test
    fun `without an add-on nothing is warmed up`() = runTest {
        addons.remove(cinemeta.url)
        viewModel.state.test {
            assertEquals(HomeContent.NoAddons, expectMostRecentItem().content)
            assertEquals(0, warmUp.asked)
        }
    }
}
