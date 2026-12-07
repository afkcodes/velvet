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
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test

/** Home tells its rows which catalogs are near the viewer, and only those are loaded. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class RowsNearTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val live = addon("Live", manifest("Live", catalogs = listOf(catalogDefinition())))
    private val catalogs = FakeCatalogRepository()

    private fun catalog(row: Int) = CatalogKey(live.key, ContentType("tv"), "c$row")

    private fun catalogRow(row: Int, waiting: Boolean = row > 3) =
        CatalogRow(
            CatalogSource(catalog(row), "Live", "Category $row"),
            if (waiting) emptyList() else listOf(metaPreview("t$row")),
            canLoadMore = false,
            isWaiting = waiting,
        )

    private fun twenty() = HomeRows((0 until ROWS).map { catalogRow(it) }, emptyList(), isRefreshing = false)

    private fun viewModel(layout: HomeLayout): HomeViewModel {
        val progress = FakeProgressRepository()
        val watchlist = FakeWatchlistRepository()
        val meta = FakeMetaRepository()
        val analysis =
            object : ArtworkAnalysis {
                override suspend fun isDarkLogo(url: String): Boolean = false
            }
        return HomeViewModel(
            layout,
            FakeAddonRepository(listOf(live)),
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

    private fun HomeViewModel.rows(): List<RowUi> = (state.value.content as HomeContent.Loaded).rows

    @Test
    fun `the rows near focus are those within two rows of it, nearest first`() {
        val content = HomeContent.Loaded(persistentListOf(), rowsUi(), persistentListOf(), isRefreshing = false)

        assertEquals(listOf(1, 0, 2, 3).map(::catalog), catalogsNear(content, setOf(key(1))))
        assertEquals(listOf(10, 9, 11, 8, 12).map(::catalog), catalogsNear(content, setOf(key(10))))
        assertEquals(
            "with no row in focus, the first",
            listOf(0, 1, 2).map(::catalog),
            catalogsNear(content, emptySet()),
        )
        assertEquals(
            "rows on the phone's screen, and two either side",
            listOf(4, 5, 3, 6, 2, 7).map(::catalog),
            catalogsNear(content, setOf(key(4), key(5))),
        )
    }

    @Test
    fun `with focus on row 1 of 20 the TV's rows load rows 0 to 3, then one more with each step down`() = runTest {
        catalogs.rows.value = twenty()
        val tv = viewModel(HomeLayout.Tv)
        tv.state.test {
            expectMostRecentItem()
            assertEquals("at rest, near the first row", listOf(0, 1, 2).map(::catalog), catalogs.near.value)

            tv.onTitleFocused(tv.rows()[1], tv.rows()[1].titles.single())
            expectMostRecentItem()
            assertEquals(listOf(1, 0, 2, 3).map(::catalog), catalogs.near.value)

            tv.onTitleFocused(tv.rows()[2], tv.rows()[2].titles.single())
            expectMostRecentItem()
            assertEquals(listOf(2, 1, 3, 0, 4).map(::catalog), catalogs.near.value)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the phone's rows load what is on screen and two rows either side`() = runTest {
        catalogs.rows.value = twenty()
        val phone = viewModel(HomeLayout.Phone)
        phone.state.test {
            expectMostRecentItem()
            // The screen's state does not change: only what the rows load does.
            phone.phoneScreen.onRowShown(key(6))
            phone.phoneScreen.onRowShown(key(7))

            assertEquals(listOf(6, 7, 5, 8, 4, 9).map(::catalog), catalogs.near.value)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `when one row changes, every other row is the very same and draws nothing new`() = runTest {
        val first = twenty()
        catalogs.rows.value = first
        val tv = viewModel(HomeLayout.Tv)
        tv.state.test {
            expectMostRecentItem()
            val before = tv.rows()

            // Row 4 lands; the repository hands every other row over as the very same object.
            catalogs.rows.value =
                first.copy(
                    rows = first.rows.mapIndexed { i, row -> if (i == 4) catalogRow(4, waiting = false) else row }
                )
            expectMostRecentItem()
            val after = tv.rows()

            assertNotSame(before[4], after[4])
            (before.indices - 4).forEach { assertSame(before[it], after[it]) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun key(row: Int) = "${live.key.value}/tv/c$row"

    private fun rowsUi() =
        persistentListOf(
            *(0 until ROWS)
                .map { row ->
                    RowUi(key(row), "Category $row", "Live", persistentListOf(), false, catalog(row))
                }
                .toTypedArray()
        )

    private companion object {
        const val ROWS = 20
    }
}
