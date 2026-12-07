package codes.afk.velvet.feature.home

import app.cash.turbine.test
import codes.afk.velvet.core.common.Outcome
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

/** Home when the installed add-ons give streams but no catalogs: it says so, and offers Cinemeta. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class HomeNoCatalogsTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val cinemeta = addon("Cinemeta", manifest("Cinemeta", catalogs = listOf(catalogDefinition())))
    private val streams = addon("Streams")
    private val addons = FakeAddonRepository(listOf(streams))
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
            addons,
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

    @Test
    fun `add-ons without a catalog are the offer of Cinemeta, not an empty screen`() = runTest {
        viewModel.state.test { assertEquals(HomeContent.NoCatalogs(), expectMostRecentItem().content) }
    }

    @Test
    fun `one add-on with a catalog is enough for the empty screen to be the ordinary one`() = runTest {
        addons.install(cinemeta)
        viewModel.state.test { assertTrue(expectMostRecentItem().content is HomeContent.Empty) }
    }

    @Test
    fun `adding Cinemeta installs its public link, not marked as AIOStreams, and Home fills`() = runTest {
        addons.addOutcome = Outcome.Success(cinemeta)
        viewModel.state.test {
            assertEquals(HomeContent.NoCatalogs(), expectMostRecentItem().content)

            viewModel.onAddCinemeta()
            val row = CatalogRow(popularMovies, listOf(metaPreview("tt1")), canLoadMore = false)
            catalogs.rows.value = HomeRows(listOf(row), emptyList(), isRefreshing = false)

            assertEquals(listOf("https://v3-cinemeta.strem.io/manifest.json"), addons.addLinks)
            assertEquals(listOf<Boolean?>(false), addons.addRequests)
            val loaded = expectMostRecentItem().content as HomeContent.Loaded
            assertEquals(listOf("tt1"), loaded.rows.single().titles.map { it.id })
        }
    }

    @Test
    fun `when Cinemeta cannot be added the offer stays and says so, and may be tried again`() = runTest {
        viewModel.state.test {
            viewModel.onAddCinemeta()
            assertEquals(HomeContent.NoCatalogs(CinemetaAdd.Failed), expectMostRecentItem().content)

            addons.addOutcome = Outcome.Success(cinemeta)
            viewModel.onAddCinemeta()
            assertEquals(2, addons.addLinks.size)
            assertTrue(expectMostRecentItem().content !is HomeContent.NoCatalogs)
        }
    }
}
