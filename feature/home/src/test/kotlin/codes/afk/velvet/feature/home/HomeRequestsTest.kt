package codes.afk.velvet.feature.home

import app.cash.turbine.Event
import app.cash.turbine.test
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.CatalogRow
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.HomeRows
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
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
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * What Home asks the add-ons about titles, counted as calls to the meta repository (each one a request when nothing is
 * remembered): only what is shown now, after focus has rested, never a whole row, nothing again on coming back, and
 * never a title's whole detail with its episodes.
 */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class HomeRequestsTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val cinemeta = addon("Cinemeta")
    private val catalogs = FakeCatalogRepository()
    private val progress = FakeProgressRepository()
    private val meta = FakeMetaRepository()
    private val art = FakeTitleArtRepository()

    private fun viewModel(layout: HomeLayout): HomeViewModel {
        val watchlist = FakeWatchlistRepository()
        return HomeViewModel(
            layout,
            FakeAddonRepository(listOf(cinemeta)),
            catalogs,
            art,
            progress,
            watchlist,
            TitleDetails(meta),
            HeroBadges(FakeQualityRepository(), VideoInfoLoader(meta)),
            CardActions(progress, watchlist, meta, FixedClock()),
            FakeReadingWarmUp(),
        )
    }

    /** A row of [count] titles, each of which an add-on can say more about (and art for, on the phone). */
    private fun row(count: Int = 20): List<String> {
        val ids = (1..count).map { "tt$it" }
        ids.forEach { id ->
            meta.respond(ContentType.Movie, id, Outcome.Success(metaDetail(id).copy(description = "Plot of $id")))
            art.art[id] = "https://img.example.net/bg-$id.jpg" to "https://img.example.net/lg-$id.png"
        }
        val source = CatalogSource(CatalogKey(cinemeta.key, ContentType.Movie, "top"), "Cinemeta", "Popular")
        catalogs.rows.value =
            HomeRows(listOf(CatalogRow(source, ids.map { metaPreview(it) }, canLoadMore = false)), emptyList(), false)
        return ids
    }

    private fun HomeViewModel.shownRow(): RowUi = (state.value.content as HomeContent.Loaded).rows.single()

    @Test
    fun `focus running across a row of 20 asks about the card it rests on and its two neighbours, no more`() = runTest {
        row()
        val tv = viewModel(HomeLayout.Tv)
        tv.state.test {
            expectMostRecentItem()
            val row = tv.shownRow()
            row.titles.take(15).forEach { tv.onTitleFocused(row, it) }

            testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS * 10)

            assertEquals("Plot of tt15", expectMostRecentItem().hero?.overview)
            assertEquals(listOf("movie:tt15", "movie:tt14", "movie:tt16"), meta.summaryRequests)
            assertTrue("never a title's whole detail", meta.detailRequests.isEmpty())
        }
    }

    @Test
    fun `focus that moves on before it has rested asks nothing`() = runTest {
        row()
        val tv = viewModel(HomeLayout.Tv)
        tv.state.test {
            expectMostRecentItem()
            val row = tv.shownRow()
            row.titles.take(10).forEach { title ->
                tv.onTitleFocused(row, title)
                testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS - 50)
            }

            assertEquals(emptyList<String>(), meta.summaryRequests)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a neighbour looked up ahead shows whole the moment focus steps to it`() = runTest {
        row()
        val tv = viewModel(HomeLayout.Tv)
        tv.state.test {
            expectMostRecentItem()
            val row = tv.shownRow()
            tv.onTitleFocused(row, row.titles[4])
            testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS + 1)

            tv.onTitleFocused(row, row.titles[5])
            testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS + 1)

            // Once focus rests on it, the hero is whole in one step: its plot came with the look-up ahead.
            val heroes = cancelAndConsumeRemainingEvents().mapNotNull { (it as? Event.Item)?.value?.hero }
            assertEquals(listOf("Plot of tt6"), heroes.filter { it.titleId == "tt6" }.map { it.overview })
        }
    }

    @Test
    fun `coming back to Home shows it as it was at once and asks nobody again`() = runTest {
        progress.record("tt9:1:2", watchedTitle("tt9", ContentType.Series), 10.minutes, 40.minutes)
        meta.respond(
            ContentType.Series,
            "tt9",
            Outcome.Success(
                metaDetail("tt9", type = ContentType.Series)
                    .copy(
                        videos = listOf(Video("tt9:1:2", "Two", 1, 2, null, "https://img.example.net/s1e2.jpg", null))
                    )
            ),
        )
        row()
        val tv = viewModel(HomeLayout.Tv)
        val before =
            tv.state.let { state ->
                var shown: HomeUiState? = null
                state.test {
                    expectMostRecentItem()
                    val row = tv.shownRow()
                    tv.onTitleFocused(row, row.titles[2])
                    testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS + 1)
                    shown = expectMostRecentItem()
                }
                checkNotNull(shown)
            }
        val asked = meta.summaryRequests.toList()

        // A title's page stays open a while: Home's state stops being collected and its work stops behind it.
        testScheduler.advanceTimeBy(60_000)

        tv.state.test {
            assertEquals(before, awaitItem())
            testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS * 10)
            expectNoEvents()
        }
        assertEquals(asked, meta.summaryRequests)
        assertEquals(
            "https://img.example.net/s1e2.jpg",
            (before.content as HomeContent.Loaded).continueWatching.single().artwork,
        )
        assertTrue("never a title's whole detail", meta.detailRequests.isEmpty())
    }

    @Test
    fun `the TV's Home asks nothing for card art and holds no pager`() = runTest {
        row()
        val tv = viewModel(HomeLayout.Tv)
        tv.state.test {
            testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS * 10)
            val state = expectMostRecentItem()

            assertTrue(state.heroes.isEmpty())
            assertTrue(art.asked.isEmpty())
            assertTrue(art.lookedUp.isEmpty())
            // The resting hero (#1), nothing else.
            assertEquals(listOf("movie:tt1"), meta.summaryRequests)
        }
    }

    @Test
    fun `a phone tile asks for its art only once it has stayed on screen`() = runTest {
        val ids = row()
        val phone = viewModel(HomeLayout.Phone)
        phone.state.test {
            expectMostRecentItem()
            val titles = phone.shownRow().titles
            // Flung past: on screen too briefly to ask.
            titles.drop(10).forEach { phone.onScreen.onArtShown(it) }
            testScheduler.advanceTimeBy(ART_REST_MILLIS - 50)
            titles.drop(10).forEach { phone.onScreen.onArtHidden(it) }
            // Resting on screen.
            titles.take(3).forEach { phone.onScreen.onArtShown(it) }
            testScheduler.advanceTimeBy(ART_REST_MILLIS + 1)

            assertEquals(ids.take(3), art.lookedUp)
            val shown = phone.shownRow().titles
            assertEquals("https://img.example.net/bg-tt1.jpg", shown.first().background)
            assertEquals(null, shown[3].background)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
