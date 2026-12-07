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
import codes.afk.velvet.core.model.MetaDetail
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
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.metaPreview
import codes.afk.velvet.core.ui.ArtworkAnalysis
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The phone hero's pages are shown once their title's detail is in, so nothing on them changes under the eye. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class HomeHeroSettledTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val cinemeta = addon("Cinemeta")
    private val catalogs = FakeCatalogRepository()
    private val meta = FakeMetaRepository()

    private val analysis =
        object : ArtworkAnalysis {
            override suspend fun isDarkLogo(url: String): Boolean = false
        }

    private val viewModel by lazy {
        val progress = FakeProgressRepository()
        val watchlist = FakeWatchlistRepository()
        HomeViewModel(
            HomeLayout.Phone,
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

    private fun showing(vararg ids: String) {
        val source = CatalogSource(CatalogKey(cinemeta.key, ContentType.Movie, "top"), "Cinemeta", "Popular")
        val row = CatalogRow(source, ids.map { metaPreview(it) }, canLoadMore = false)
        catalogs.rows.value = HomeRows(listOf(row), emptyList(), isRefreshing = false)
    }

    /** Title [id]'s detail, which comes when the test emits it. */
    private fun detailOnItsWay(id: String): MutableSharedFlow<Outcome<MetaDetail>> =
        MutableSharedFlow<Outcome<MetaDetail>>(replay = 1).also { meta.respond(ContentType.Movie, id, it) }

    private fun HomeUiState.hero(id: String) = heroes.first { it.titleId == id }

    @Test
    fun `a hero is held back until its detail comes, and comes with it`() = runTest {
        val detail = detailOnItsWay("tt1")
        showing("tt1")
        viewModel.state.test {
            assertFalse("not shown before its detail", expectMostRecentItem().hero("tt1").settled)

            detail.emit(Outcome.Success(metaDetail("tt1", name = "The Long Shore").copy(logo = "https://logo")))
            val settled = expectMostRecentItem().hero("tt1")
            assertTrue(settled.settled)
            assertEquals("https://logo", settled.logo)
        }
    }

    @Test
    fun `a hero nobody can say more about is shown at once as the catalogs have it`() = runTest {
        showing("tt1")
        viewModel.state.test {
            val hero = expectMostRecentItem().hero("tt1")
            assertTrue(hero.settled)
            assertEquals("Title tt1", hero.name)
        }
    }

    @Test
    fun `a hero whose detail is slow is shown as the catalogs have it once the wait is over`() = runTest {
        detailOnItsWay("tt1")
        showing("tt1", "tt2")
        viewModel.state.test {
            val waiting = expectMostRecentItem()
            assertFalse(waiting.hero("tt1").settled)
            assertTrue("tt2 has nothing to wait for", waiting.hero("tt2").settled)

            testScheduler.advanceTimeBy(HERO_DETAIL_WAIT_MILLIS - 1)
            assertFalse(viewModel.state.value.hero("tt1").settled)
            testScheduler.advanceTimeBy(2)
            val late = expectMostRecentItem().hero("tt1")
            assertTrue(late.settled)
            assertEquals("Title tt1", late.name)
        }
    }
}
