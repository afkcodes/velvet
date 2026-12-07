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
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.metaPreview
import codes.afk.velvet.core.testing.watchedTitle
import codes.afk.velvet.core.ui.ArtworkAnalysis
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Reading whether a logo is dark decodes the logo, so Home reads only the logos a hero shows: a continue-watching card
 * shows none, and there is a card for everything being watched.
 */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class HomeLogoReadsTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val cinemeta = addon("Cinemeta")
    private val catalogs = FakeCatalogRepository()
    private val progress = FakeProgressRepository()
    private val meta = FakeMetaRepository()

    /** The logos whose pictures were read, in order. */
    private val read = mutableListOf<String>()

    private val analysis =
        object : ArtworkAnalysis {
            override suspend fun isDarkLogo(url: String): Boolean {
                read += url
                return false
            }
        }

    private val viewModel by lazy {
        val watchlist = FakeWatchlistRepository()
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

    @Test
    fun `only the hero's logo is read, never those of the cards of what is being watched`() = runTest {
        val watching = listOf("tt1", "tt2", "tt3")
        watching.forEach { id ->
            progress.record(id, watchedTitle(id), position = 10.minutes, duration = 100.minutes)
            val logo = "https://img.example.net/$id-logo.png"
            meta.respond(ContentType.Movie, id, Outcome.Success(metaDetail(id).copy(logo = logo)))
        }
        val source = CatalogSource(CatalogKey(cinemeta.key, ContentType.Movie, "top"), "Cinemeta", "Popular")
        catalogs.rows.value =
            HomeRows(listOf(CatalogRow(source, listOf(metaPreview("tt9")), false)), emptyList(), false)

        viewModel.state.test {
            expectMostRecentItem()
            testScheduler.advanceTimeBy(FOCUS_REST_MILLIS + 1)
            val state = expectMostRecentItem()
            assertEquals(watching.size, (state.content as HomeContent.Loaded).continueWatching.size)
            val hero = checkNotNull(state.hero)
            assertEquals("https://img.example.net/${hero.titleId}-logo.png", hero.logo)
            assertEquals(listOf(hero.logo), read)
        }
    }
}
