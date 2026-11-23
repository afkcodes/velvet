package codes.afk.velvet.feature.search

import app.cash.turbine.test
import codes.afk.velvet.core.data.AddonSearch
import codes.afk.velvet.core.data.AddonSearchStatus
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.SearchState
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.testing.FakeCatalogRepository
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FakeSearchRepository
import codes.afk.velvet.core.testing.FakeTitleArtRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.catalogDefinition
import codes.afk.velvet.core.testing.manifest
import codes.afk.velvet.core.testing.metaPreview
import codes.afk.velvet.core.ui.ArtworkAnalysis
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** What Search says about the catalogs that did not answer, and Try again. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class SearchMissedTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val repository = FakeSearchRepository()
    private val analysis =
        object : ArtworkAnalysis {
            override suspend fun isDarkLogo(url: String): Boolean = false
        }
    private val progress = FakeProgressRepository()
    private val watchlist = FakeWatchlistRepository()
    private val viewModel by lazy {
        SearchViewModel(
            repository,
            FakeMetaRepository(),
            FakeCatalogRepository(),
            FakeTitleArtRepository(),
            analysis,
            watchlist,
            CardActions(progress, watchlist, FakeMetaRepository(), FixedClock()),
        )
    }

    private val dune = metaPreview("tt1", "Dune")
    private val severance = metaPreview("tt2", "Severance", ContentType.Series)

    private fun found(
        query: String,
        movies: List<MetaPreview> = emptyList(),
        series: List<MetaPreview> = emptyList(),
        addons: List<AddonSearch> = emptyList(),
        missed: List<codes.afk.velvet.core.data.MissedCatalog> = emptyList(),
    ) = SearchState.Results(query, movies, series, (movies + series).firstOrNull(), addons, false, missed)

    private fun addon(name: String) = Addon(AddonUrl.parse("https://$name.example/manifest.json")!!, manifest(name))

    private fun missed(addon: Addon, type: ContentType) =
        codes.afk.velvet.core.data.MissedCatalog(addon, catalogDefinition(type = type))

    @Test
    fun `nothing found says which add-ons could not search, and names what did not answer`() = runTest {
        val down = addon("Down")
        val lines =
            listOf(
                AddonSearch("Cinemeta", AddonSearchStatus.Found(0)),
                AddonSearch("Samples", AddonSearchStatus.CannotSearch),
                AddonSearch("Down", AddonSearchStatus.DidNotAnswer),
            )
        repository.respond("zzz", found("zzz", addons = lines, missed = listOf(missed(down, ContentType.Movie))))

        viewModel.state.test {
            viewModel.onQueryChange("zzz")
            val content = expectMostRecentItem().content as SearchContent.Empty

            assertEquals(listOf(AddonLineStatus.Found, AddonLineStatus.CannotSearch), content.lines.map { it.status })
            assertEquals(listOf(MissedCatalog("Down", ContentType.Movie)), content.missed.catalogs)
        }
    }

    @Test
    fun `a catalog that did not answer is named beside the titles that did`() = runTest {
        val cinemeta = addon("Cinemeta")
        repository.respond(
            "dune",
            found("dune", series = listOf(severance), missed = listOf(missed(cinemeta, ContentType.Movie))),
        )

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            val content = expectMostRecentItem().content as SearchContent.Found

            assertEquals(listOf(severance), content.series)
            assertEquals(Missed(persistentListOf(MissedCatalog("Cinemeta", ContentType.Movie))), content.missed)
        }
    }

    @Test
    fun `Try again asks the repository once, shows that it is asking, then shows what it found`() = runTest {
        val cinemeta = addon("Cinemeta")
        val first = found("dune", series = listOf(severance), missed = listOf(missed(cinemeta, ContentType.Movie)))
        repository.respond("dune", first)
        repository.respondToRetry(found("dune", movies = listOf(dune), series = listOf(severance)))

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            viewModel.onRetryMissed()
            val content = expectMostRecentItem().content as SearchContent.Found

            assertEquals(listOf(first), repository.retried)
            assertEquals(listOf(dune), content.movies)
            assertEquals(listOf(severance), content.series)
            assertEquals(Missed(), content.missed)
        }
    }

    @Test
    fun `Try again with nothing missed asks nobody`() = runTest {
        repository.respond("dune", found("dune", movies = listOf(dune)))

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            viewModel.onRetryMissed()
            expectMostRecentItem()
        }

        assertEquals(emptyList<SearchState.Results>(), repository.retried)
    }

    @Test
    fun `a new query forgets what Try again found`() = runTest {
        val cinemeta = addon("Cinemeta")
        repository.respond(
            "dune",
            found("dune", series = listOf(severance), missed = listOf(missed(cinemeta, ContentType.Movie))),
        )
        repository.respondToRetry(found("dune", movies = listOf(dune), series = listOf(severance)))

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            viewModel.onRetryMissed()
            viewModel.onClear()
            viewModel.onQueryChange("dune")

            val content = expectMostRecentItem().content as SearchContent.Found
            assertEquals(emptyList<MetaPreview>(), content.movies)
            assertEquals(1, content.missed.catalogs.size)
        }
    }
}
