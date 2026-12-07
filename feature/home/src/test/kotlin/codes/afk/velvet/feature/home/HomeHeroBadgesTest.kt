package codes.afk.velvet.feature.home

import app.cash.turbine.test
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.CatalogRow
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.HomeRows
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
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
import codes.afk.velvet.core.ui.ArtworkAnalysis
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The phone hero's quality badges: asked for when a page is shown, never holding the hero up. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class HomeHeroBadgesTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val cinemeta = addon("Cinemeta")
    private val catalogs = FakeCatalogRepository()
    private val progress = FakeProgressRepository()
    private val watchlist = FakeWatchlistRepository()
    private val meta = FakeMetaRepository()
    private val quality = FakeQualityRepository()

    private val analysis =
        object : ArtworkAnalysis {
            override suspend fun isDarkLogo(url: String): Boolean = false
        }

    private val viewModel by lazy {
        HomeViewModel(
            HomeLayout.Phone,
            FakeAddonRepository(listOf(cinemeta)),
            catalogs,
            FakeTitleArtRepository(),
            progress,
            watchlist,
            TitleDetails(meta, analysis),
            HeroBadges(quality, VideoInfoLoader(meta)),
            CardActions(progress, watchlist, meta, FixedClock()),
            FakeReadingWarmUp(),
        )
    }

    private val best = QualitySummary(Resolution.Uhd, DynamicRange.DolbyVision, AudioFormat.Atmos, captions = true)

    private fun row(type: ContentType, vararg ids: String) =
        CatalogRow(
            CatalogSource(CatalogKey(cinemeta.key, type, "top"), "Cinemeta", "Popular"),
            ids.map { metaPreview(it, type = type) },
            canLoadMore = false,
        )

    private fun showing(row: CatalogRow) {
        catalogs.rows.value = HomeRows(listOf(row), emptyList(), isRefreshing = false)
    }

    private fun HomeUiState.badgesOf(titleId: String) = heroes.first { it.titleId == titleId }.badges

    @Test
    fun `badges join a hero once its page has been shown`() = runTest {
        showing(row(ContentType.Movie, "tt1", "tt2"))
        quality.respond("tt1", best)
        viewModel.state.test {
            assertTrue(expectMostRecentItem().heroes.all { it.badges.isEmpty() })
            assertTrue(quality.requests.isEmpty())

            viewModel.onHeroShown("movie:tt1")
            val shown = expectMostRecentItem()
            assertEquals(listOf("4K", "Dolby Vision", "Atmos", "CC"), shown.badgesOf("tt1"))
            assertTrue(shown.badgesOf("tt2").isEmpty())
            assertEquals(listOf(ContentType.Movie to "tt1"), quality.requests)
        }
    }

    @Test
    fun `the hero shows at once and its badges follow when they arrive`() = runTest {
        showing(row(ContentType.Movie, "tt1"))
        quality.respond("tt1", best)
        quality.answering.value = false
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onHeroShown("movie:tt1")
            // Nothing changes while the badges are being asked for: the hero is already there.
            val waiting = viewModel.state.value
            assertEquals("Title tt1", waiting.heroes.single().name)
            assertTrue(waiting.badgesOf("tt1").isEmpty())

            quality.answering.value = true
            assertEquals(4, expectMostRecentItem().badgesOf("tt1").size)
        }
    }

    @Test
    fun `a hero whose video has nothing to show is known to have no badges, and one still asked about is not`() =
        runTest {
            showing(row(ContentType.Movie, "tt1", "tt2"))
            quality.respond("tt1", QualitySummary(Resolution.Sd, null, null, captions = false))
            viewModel.state.test {
                assertTrue(
                    "nothing is known before a page is shown",
                    expectMostRecentItem().heroes.none { it.badgesKnown },
                )
                viewModel.onHeroShown("movie:tt1")
                val answered = expectMostRecentItem().heroes
                assertTrue(answered.first { it.titleId == "tt1" }.let { it.badgesKnown && it.badges.isEmpty() })
                assertTrue("tt2 was never shown", !answered.first { it.titleId == "tt2" }.badgesKnown)
            }
        }

    @Test
    fun `a series has the badges of its first episode`() = runTest {
        showing(row(ContentType.Series, "tt9"))
        val episodes =
            listOf(
                Video("tt9:0:1", "Special", 0, 1, null, null, null),
                Video("tt9:1:2", "Second", 1, 2, null, null, null),
                Video("tt9:1:1", "Pilot", 1, 1, null, null, null),
            )
        meta.respond(
            ContentType.Series,
            "tt9",
            Outcome.Success(metaDetail("tt9", type = ContentType.Series).copy(videos = episodes)),
        )
        quality.respond("tt9:1:1", QualitySummary(Resolution.FullHd, DynamicRange.Hdr10, AudioFormat.Surround51, false))
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onHeroShown("series:tt9")
            assertEquals(listOf("1080p", "HDR10", "5.1"), expectMostRecentItem().badgesOf("tt9"))
            assertEquals(listOf(ContentType.Series to "tt9:1:1"), quality.requests)
        }
    }

    @Test
    fun `a title in the pager that is being watched has the badges of the episode it resumes`() = runTest {
        progress.record("tt5:2:5", watchedTitle("tt5", ContentType.Series), 10.minutes, 45.minutes)
        showing(row(ContentType.Series, "tt5"))
        quality.respond("tt5:2:5", best)
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onHeroShown("series:tt5")
            assertEquals(4, expectMostRecentItem().badgesOf("tt5").size)
            assertEquals(listOf(ContentType.Series to "tt5:2:5"), quality.requests)
        }
    }

    @Test
    fun `badges stay empty when nothing is known, or nothing worth a badge`() = runTest {
        showing(row(ContentType.Movie, "tt1", "tt2"))
        quality.respond("tt2", QualitySummary(Resolution.Hd, null, null, captions = false))
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onHeroShown("movie:tt1")
            viewModel.onHeroShown("movie:tt2")
            // Both answered, with nothing to show: known to have none, so their rows can close.
            val state = expectMostRecentItem()
            assertTrue(state.badgesOf("tt1").isEmpty())
            assertTrue(state.badgesOf("tt2").isEmpty())
            assertTrue(state.heroes.all { it.badgesKnown })
            assertEquals(2, quality.requests.size)
        }
    }

    @Test
    fun `a hero that leaves the pager stops being asked about`() = runTest {
        showing(row(ContentType.Movie, "tt1", "tt2"))
        quality.answering.value = false
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onHeroShown("movie:tt1")
            assertEquals(listOf(ContentType.Movie to "tt1"), quality.requests)

            showing(row(ContentType.Movie, "tt7", "tt8"))
            assertEquals(listOf("tt7", "tt8"), expectMostRecentItem().heroes.map { it.titleId })
            assertEquals(listOf("tt1"), quality.cancelled)
        }
    }

    @Test
    fun `a hero shown again is not asked about again`() = runTest {
        showing(row(ContentType.Movie, "tt1", "tt2"))
        quality.respond("tt1", best)
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onHeroShown("movie:tt1")
            viewModel.onHeroShown("movie:tt2")
            viewModel.onHeroShown("movie:tt1")
            expectMostRecentItem()
            assertEquals(listOf(ContentType.Movie to "tt1", ContentType.Movie to "tt2"), quality.requests)
        }
    }

    @Test
    fun `only heroes are asked about`() = runTest {
        showing(row(ContentType.Movie, "tt1"))
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onHeroShown("movie:tt99")
            assertTrue(quality.requests.isEmpty())
            assertTrue(viewModel.state.value.heroes.single().badges.isEmpty())
        }
    }

    @Test
    fun `nothing is asked any more once the screen has been gone for five seconds`() = runTest {
        showing(row(ContentType.Movie, "tt1"))
        quality.answering.value = false
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onHeroShown("movie:tt1")
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(quality.cancelled.isEmpty())

        testScheduler.advanceTimeBy(5_001) // the state stops 5 s after its last collector
        assertEquals(listOf("tt1"), quality.cancelled)
    }
}
