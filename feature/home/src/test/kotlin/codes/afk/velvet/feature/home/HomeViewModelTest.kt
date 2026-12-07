package codes.afk.velvet.feature.home

import app.cash.turbine.test
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.CatalogFailure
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
import codes.afk.velvet.core.testing.catalogDefinition
import codes.afk.velvet.core.testing.manifest
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.metaPreview
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.persistentListOf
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

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class HomeViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val cinemeta = addon("Cinemeta", manifest("Cinemeta", catalogs = listOf(catalogDefinition())))
    private val addons = FakeAddonRepository(listOf(cinemeta))
    private val catalogs = FakeCatalogRepository()
    private val progress = FakeProgressRepository()
    private val watchlist = FakeWatchlistRepository()
    private val meta = FakeMetaRepository()
    private val darkLogos = mutableSetOf<String>()

    /** The TV's Home, which most of these tests are about. */
    private val viewModel by lazy { viewModelFor(HomeLayout.Tv) }

    /** The phone's Home, for its pager of heroes. */
    private val phone by lazy { viewModelFor(HomeLayout.Phone) }

    private fun viewModelFor(layout: HomeLayout): HomeViewModel {
        val badges = HeroBadges(FakeQualityRepository(), VideoInfoLoader(meta))
        return HomeViewModel(
            layout,
            addons,
            catalogs,
            FakeTitleArtRepository(),
            progress,
            watchlist,
            TitleDetails(meta),
            badges,
            CardActions(progress, watchlist, meta, FixedClock()),
            FakeReadingWarmUp(),
        )
    }

    private fun source(id: String, name: String, type: ContentType = ContentType.Movie) =
        CatalogSource(CatalogKey(cinemeta.key, type, id), "Cinemeta", name)

    private val popularMovies = source("top", "Popular movies")
    private val popularSeries = source("top", "Popular series", ContentType.Series)

    private fun movies(vararg ids: String) = CatalogRow(popularMovies, ids.map { metaPreview(it) }, canLoadMore = true)

    private fun series(vararg ids: String) =
        CatalogRow(popularSeries, ids.map { metaPreview(it, type = ContentType.Series) }, canLoadMore = false)

    private fun home(
        vararg rows: CatalogRow,
        failures: List<CatalogFailure> = emptyList(),
        refreshing: Boolean = false,
    ) = HomeRows(rows.toList(), failures, refreshing)

    private fun HomeUiState.loaded() = content as HomeContent.Loaded

    @Test
    fun `without an add-on there is nothing to show but the way to add one`() = runTest {
        addons.remove(cinemeta.url)
        viewModel.state.test { assertEquals(HomeContent.NoAddons, expectMostRecentItem().content) }
    }

    @Test
    fun `rows still being asked for show as loading, then cached rows, then the refreshed ones`() = runTest {
        catalogs.rows.value = home(refreshing = true)
        viewModel.state.test {
            assertEquals(HomeContent.Loading, expectMostRecentItem().content)

            catalogs.rows.value = home(movies("tt1", "tt2"), refreshing = true)
            val cached = expectMostRecentItem().loaded()
            assertEquals(listOf("tt1", "tt2"), cached.rows.single().titles.map { it.id })
            assertTrue(cached.isRefreshing)

            catalogs.rows.value = home(movies("tt1", "tt2", "tt3"), series("tt9"), refreshing = false)
            val refreshed = expectMostRecentItem().loaded()
            assertEquals(listOf("Popular movies", "Popular series"), refreshed.rows.map { it.heading })
            assertEquals(listOf("tt1", "tt2", "tt3"), refreshed.rows.first().titles.map { it.id })
            assertFalse(refreshed.isRefreshing)
            assertTrue(refreshed.notices.isEmpty())
        }
    }

    @Test
    fun `a catalog that did not answer is a notice and the other rows stay`() = runTest {
        catalogs.rows.value = home(movies("tt1"), failures = listOf(CatalogFailure(popularSeries, DomainError.Timeout)))
        viewModel.state.test {
            val loaded = expectMostRecentItem().loaded()
            assertEquals(listOf("tt1"), loaded.rows.single().titles.map { it.id })
            assertEquals(listOf("No answer from Cinemeta · Popular series"), loaded.notices.toList())
        }
    }

    @Test
    fun `add-ons that give nothing are an empty screen that says who did not answer`() = runTest {
        catalogs.rows.value = home(failures = listOf(CatalogFailure(popularMovies, DomainError.Network)))
        viewModel.state.test {
            val content = expectMostRecentItem().content
            assertEquals(HomeContent.Empty(persistentListOf("No answer from Cinemeta · Popular movies")), content)
        }
    }

    @Test
    fun `continue watching shows what was remembered, then the episode's still`() = runTest {
        progress.record(
            "tt5:2:5",
            watchedTitle("tt5", ContentType.Series),
            position = 14.minutes,
            duration = 45.minutes,
        )
        catalogs.rows.value = home(movies("tt1"))
        val detail =
            metaDetail("tt5", "Severance", ContentType.Series)
                .copy(
                    background = "https://img.example.net/tt5-bg.jpg",
                    logo = "https://img.example.net/tt5-logo.png",
                    videos =
                        listOf(
                            Video(
                                "tt5:2:5",
                                "Trojan's Horse",
                                2,
                                5,
                                null,
                                "https://img.example.net/s2e5.jpg",
                                "An episode.",
                            )
                        ),
                )
        meta.respond(ContentType.Series, "tt5", Outcome.Success(detail))
        darkLogos += "https://img.example.net/tt5-logo.png"

        viewModel.state.test {
            val card = expectMostRecentItem().loaded().continueWatching.single()
            assertEquals("S2 · E5 · 31 min left", card.label)
            assertEquals("31 min left", card.timeLeft)
            assertEquals(14f / 45f, card.fraction, 0.001f)
            assertEquals("https://img.example.net/s2e5.jpg", card.artwork)
        }
    }

    @Test
    fun `a title with no detail yet shows its poster on the card`() = runTest {
        progress.record("tt1", watchedTitle("tt1"), position = 10.minutes, duration = 100.minutes)
        catalogs.rows.value = home(movies("tt2"))
        viewModel.state.test {
            val card = expectMostRecentItem().loaded().continueWatching.single()
            assertEquals("https://img.example.net/tt1.jpg", card.artwork)
        }
    }

    @Test
    fun `the hero is the first thing to continue, once the detail has arrived`() = runTest {
        progress.record("tt1", watchedTitle("tt1"), position = 10.minutes, duration = 100.minutes)
        catalogs.rows.value = home(movies("tt2"))
        val background = "https://img.example.net/tt1-bg.jpg"
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1").copy(background = background)))

        viewModel.state.test {
            val first = expectMostRecentItem()
            assertEquals("Title tt1", first.hero?.name)
            assertEquals("Resume", first.hero?.resumeLabel)

            testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS + 1)
            assertEquals(background, expectMostRecentItem().hero?.backdrop)
        }
    }

    @Test
    fun `a resumed film keeps the facts of any other hero, and the Play button says what is left`() = runTest {
        progress.record("tt1", watchedTitle("tt1"), position = 86.minutes, duration = 100.minutes)
        catalogs.rows.value = home(movies("tt2"))
        meta.respond(
            ContentType.Movie,
            "tt1",
            Outcome.Success(
                metaDetail("tt1")
                    .copy(
                        releaseInfo = "2010",
                        imdbRating = 7.6,
                        genres = listOf("Animation", "Short"),
                        runtime = "100 min",
                    )
            ),
        )

        viewModel.state.test {
            expectMostRecentItem()
            testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS + 1)
            val hero = checkNotNull(expectMostRecentItem().hero)
            assertEquals(listOf("2010", "1 h 40 min", "Animation, Short", "IMDb 7.6"), hero.facts.toList())
            assertEquals("Resume", hero.resumeLabel)
            assertEquals("14 min left", hero.timeLeft)
        }
    }

    @Test
    fun `the phone's pager ranks the first two rows in turn, five titles in all`() = runTest {
        catalogs.rows.value = home(movies("tt1", "tt2", "tt3", "tt4"), series("tt5", "tt6", "tt7"))
        phone.state.test {
            val heroes = expectMostRecentItem().heroes
            assertEquals(listOf("tt1", "tt5", "tt2", "tt6", "tt3"), heroes.map { it.titleId })
            assertEquals(
                listOf(
                    "#1 in Popular movies",
                    "#1 in Popular series",
                    "#2 in Popular movies",
                    "#2 in Popular series",
                    "#3 in Popular movies",
                ),
                heroes.map { it.eyebrow },
            )
        }
    }

    @Test
    fun `the pager has the first titles when nothing is being watched, and nothing while loading`() = runTest {
        catalogs.rows.value = home(refreshing = true)
        phone.state.test {
            assertTrue(expectMostRecentItem().heroes.isEmpty())

            catalogs.rows.value = home(movies("tt1", "tt2"), refreshing = false)
            assertEquals(listOf("tt1", "tt2"), expectMostRecentItem().heroes.map { it.titleId })
        }
    }

    @Test
    fun `without anything to continue the hero is the first title of the first row`() = runTest {
        catalogs.rows.value = home(movies("tt1", "tt2"))
        viewModel.state.test {
            val hero = expectMostRecentItem().hero
            assertEquals("Title tt1", hero?.name)
            assertEquals("#1 in Popular movies", hero?.eyebrow)
        }
    }

    @Test
    fun `the hero follows the card focus rests on, never one focus passes over, and asks the add-on once`() = runTest {
        catalogs.rows.value = home(movies("tt1", "tt2", "tt3"))
        meta.respond(ContentType.Movie, "tt3", Outcome.Success(metaDetail("tt3").copy(description = "Third plot")))
        viewModel.state.test {
            assertEquals("Title tt1", expectMostRecentItem().hero?.name)
            val row = awaitRow()
            viewModel.onTitleFocused(row, row.titles[1])
            testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS / 2)
            viewModel.onTitleFocused(row, row.titles[2])
            testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS - 1)
            assertEquals("not yet: focus has not rested", "Title tt1", expectMostRecentItem().hero?.name)
            assertTrue("nobody is asked about a card focus passes over", "tt2" !in meta.summaryRequests)

            testScheduler.advanceTimeBy(2)
            val rested = expectMostRecentItem().hero
            assertEquals("Title tt3", rested?.name)
            assertEquals("Third plot", rested?.overview)
            assertEquals("its row is its eyebrow", row.heading, rested?.eyebrow)
            assertEquals("${row.key}/tt3", viewModel.lastFocusedKey)
        }
    }

    private fun awaitRow(): RowUi = viewModel.state.value.loaded().rows.first()

    @Test
    fun `the movies and series pages show only their own titles`() = runTest {
        progress.record("tt1", watchedTitle("tt1"), 10.minutes, 100.minutes)
        progress.record("tt5:1:1", watchedTitle("tt5", ContentType.Series), 10.minutes, 40.minutes)
        catalogs.rows.value = home(movies("tt2"), series("tt6"))
        viewModel.state.test {
            val all = expectMostRecentItem().loaded()
            assertEquals(2, all.rows.size)
            assertEquals(2, all.continueWatching.size)

            viewModel.onTabSelected(HomeTab.Series)
            val seriesOnly = expectMostRecentItem()
            assertEquals(HomeTab.Series, seriesOnly.tab)
            assertEquals(listOf("Popular series"), seriesOnly.loaded().rows.map { it.heading })
            assertEquals(listOf("tt5"), seriesOnly.loaded().continueWatching.map { it.titleId })

            viewModel.onTabSelected(HomeTab.Movies)
            val moviesOnly = expectMostRecentItem().loaded()
            assertEquals(listOf("Popular movies"), moviesOnly.rows.map { it.heading })
            assertEquals(listOf("tt1"), moviesOnly.continueWatching.map { it.titleId })
        }
    }

    @Test
    fun `reaching the end of a row asks for its next page`() = runTest {
        catalogs.rows.value = home(movies("tt1"), series("tt9"))
        viewModel.state.test {
            val row = expectMostRecentItem().loaded().rows.first()
            viewModel.onLoadMore(row.key)
            assertEquals(listOf(popularMovies), catalogs.loadMoreRequests)
            viewModel.onLoadMore("unknown/row")
            assertEquals(1, catalogs.loadMoreRequests.size)
            assertNotNull(viewModel.state.value.hero)
        }
    }

    @Test
    fun `two catalogs both called Popular become two rows that say what they are`() = runTest {
        val movieCatalog = CatalogRow(source("top", "Popular"), listOf(metaPreview("tt1")), canLoadMore = false)
        val seriesCatalog =
            CatalogRow(
                source("top", "Popular", ContentType.Series),
                listOf(metaPreview("tt2", type = ContentType.Series)),
                canLoadMore = false,
            )
        catalogs.rows.value = home(movieCatalog, seriesCatalog)
        viewModel.state.test {
            assertEquals(
                listOf("Popular Movies", "Popular Series"),
                expectMostRecentItem().loaded().rows.map { it.heading },
            )
        }
    }

    @Test
    fun `the hero shows the runtime as hours and minutes`() = runTest {
        catalogs.rows.value = home(movies("tt1"))
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1").copy(runtime = "173 min")))
        viewModel.state.test {
            expectMostRecentItem()
            testScheduler.advanceTimeBy(HERO_FOLLOW_MILLIS + 1)
            assertEquals("2 h 53 min", expectMostRecentItem().hero?.runtime)
        }
    }

    @Test
    fun `a hero knows whether its title is on the watchlist, and follows the list`() = runTest {
        catalogs.rows.value = home(movies("tt1", "tt2"))
        phone.state.test {
            assertFalse(expectMostRecentItem().heroes.first().onWatchlist)

            watchlist.add(watchedTitle("tt1"))
            val listed = expectMostRecentItem().heroes
            assertTrue(listed.first { it.titleId == "tt1" }.onWatchlist)
            assertFalse(listed.first { it.titleId == "tt2" }.onWatchlist)

            watchlist.remove(ContentType.Movie, "tt1")
            assertFalse(expectMostRecentItem().heroes.first().onWatchlist)
        }
    }
}
