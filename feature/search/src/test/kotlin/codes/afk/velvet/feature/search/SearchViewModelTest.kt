package codes.afk.velvet.feature.search

import app.cash.turbine.test
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonSearch
import codes.afk.velvet.core.data.AddonSearchStatus
import codes.afk.velvet.core.data.Browse
import codes.afk.velvet.core.data.BrowseGenre
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.SearchState
import codes.afk.velvet.core.data.toSubject
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.testing.FakeCatalogRepository
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FakeSearchRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.catalogDefinition
import codes.afk.velvet.core.testing.manifest
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.metaPreview
import codes.afk.velvet.core.ui.ArtworkAnalysis
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class SearchViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val repository = FakeSearchRepository()
    private val meta = FakeMetaRepository()
    private val darkLogos = mutableSetOf<String>()
    private val analysis =
        object : ArtworkAnalysis {
            override suspend fun isDarkLogo(url: String): Boolean = url in darkLogos
        }
    private val progress = FakeProgressRepository()
    private val watchlist = FakeWatchlistRepository()
    private val catalogs = FakeCatalogRepository()
    private val viewModel by lazy {
        SearchViewModel(
            repository,
            meta,
            catalogs,
            analysis,
            watchlist,
            CardActions(progress, watchlist, meta, FixedClock()),
        )
    }

    private val dune = metaPreview("tt1", "Dune")
    private val severance = metaPreview("tt2", "Severance", ContentType.Series)

    private fun found(
        query: String,
        movies: List<MetaPreview> = emptyList(),
        series: List<MetaPreview> = emptyList(),
        addons: List<AddonSearch> = emptyList(),
        isSearching: Boolean = false,
        missed: List<codes.afk.velvet.core.data.MissedCatalog> = emptyList(),
    ) = SearchState.Results(query, movies, series, (movies + series).firstOrNull(), addons, isSearching, missed)

    private fun addon(name: String) = Addon(AddonUrl.parse("https://$name.example/manifest.json")!!, manifest(name))

    private fun missed(addon: Addon, type: ContentType) =
        codes.afk.velvet.core.data.MissedCatalog(addon, catalogDefinition(type = type))

    @Test
    fun `with nothing typed the genres to browse come under the recent searches, worked out once`() = runTest {
        val popular = CatalogKey(AddonKey("cinemeta"), ContentType.Movie, "top")
        catalogs.browse = Browse(popular, listOf(BrowseGenre("Action", "action.jpg"), BrowseGenre("Drama", null)))
        repository.remember("arrival")

        viewModel.state.test {
            val shown = expectMostRecentItem()
            assertEquals(
                listOf(BrowseTile(popular, "Action", "action.jpg"), BrowseTile(popular, "Drama", null)),
                shown.browse,
            )
            assertEquals(listOf("arrival"), shown.recent)

            viewModel.onQueryChange("d")
            viewModel.onClear()
            assertEquals(2, expectMostRecentItem().browse.size)
        }
        assertEquals(1, catalogs.browseRequests)
    }

    @Test
    fun `no catalog that lists its genres leaves nothing to browse`() = runTest {
        viewModel.state.test { assertTrue(expectMostRecentItem().browse.isEmpty()) }
    }

    @Test
    fun `an empty field shows the recent searches and no results`() = runTest {
        repository.remember("arrival")

        viewModel.state.test {
            val state = expectMostRecentItem()

            assertEquals(SearchContent.Idle, state.content)
            assertEquals(listOf("arrival"), state.recent)
        }
    }

    @Test
    fun `typing a query shows it in the field at once and searches it`() = runTest {
        repository.respond("dune", found("dune", movies = listOf(dune)))

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            val state = expectMostRecentItem()

            assertEquals("dune", state.query)
            val content = state.content as SearchContent.Found
            assertEquals(listOf(dune), content.movies)
            assertEquals(dune, content.top?.title)
        }
    }

    @Test
    fun `movies and series arrive in their own lists`() = runTest {
        repository.respond("sev", found("sev", movies = listOf(dune), series = listOf(severance)))

        viewModel.state.test {
            viewModel.onQueryChange("sev")
            val content = expectMostRecentItem().content as SearchContent.Found

            assertEquals(listOf(severance), content.series)
            assertEquals(listOf(dune), content.movies)
        }
    }

    @Test
    fun `while the first add-on has not answered the screen says it is searching`() = runTest {
        repository.respond("dune", found("dune", isSearching = true))

        viewModel.state.test {
            viewModel.onQueryChange("dune")

            assertEquals(SearchContent.Searching, expectMostRecentItem().content)
        }
    }

    @Test
    fun `an add-on that is still working is a line, and the others' titles are already shown`() = runTest {
        val lines =
            listOf(
                AddonSearch("Cinemeta", AddonSearchStatus.Found(1)),
                AddonSearch("Slow", AddonSearchStatus.Searching),
            )
        repository.respond("dune", found("dune", movies = listOf(dune), addons = lines, isSearching = true))

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            val content = expectMostRecentItem().content as SearchContent.Found

            assertEquals(true, content.isSearching)
            assertEquals(
                listOf(AddonLine("Cinemeta", AddonLineStatus.Found, 1), AddonLine("Slow", AddonLineStatus.Searching)),
                content.lines,
            )
        }
    }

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

    @Test
    fun `nothing found offers the alternatives a moment after the empty answer`() = runTest {
        repository.respond("dune prophcy", found("dune prophcy"))
        repository.suggest("dune prophcy", "dune: prophecy", "dune")

        viewModel.state.test {
            viewModel.onQueryChange("dune prophcy")
            val content = expectMostRecentItem().content as SearchContent.Empty

            assertEquals(listOf("dune: prophecy", "dune"), content.suggestions.toList())
        }
    }

    @Test
    fun `nothing found and nothing to suggest stays plainly empty`() = runTest {
        repository.respond("zzzz", found("zzzz"))

        viewModel.state.test {
            viewModel.onQueryChange("zzzz")

            assertEquals(
                emptyList<String>(),
                (expectMostRecentItem().content as SearchContent.Empty).suggestions.toList(),
            )
        }
    }

    @Test
    fun `choosing a suggestion fills the field and searches for it`() = runTest {
        repository.respond("dune prophcy", found("dune prophcy"))
        repository.respond("dune", found("dune", movies = listOf(dune)))

        viewModel.state.test {
            viewModel.onQueryChange("dune prophcy")
            viewModel.onQueryChange("dune")

            val state = expectMostRecentItem()
            assertEquals("dune", state.query)
            assertEquals(listOf(dune), (state.content as SearchContent.Found).movies.toList())
        }
    }

    @Test
    fun `long-pressing a result opens its menu, and choosing an edit closes it and does it`() = runTest {
        repository.respond("dune", found("dune", movies = listOf(dune)))

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            viewModel.menu.open(dune.toSubject())
            val menu = expectMostRecentItem().menu!!
            assertEquals("tt1", menu.title.id)

            viewModel.menu.choose(CardAction.AddToList(menu.title))

            assertEquals(null, expectMostRecentItem().menu)
            assertEquals(listOf("tt1"), watchlist.items.first().map { it.id })
        }
    }

    @Test
    fun `clearing the field goes back to the recent searches`() = runTest {
        repository.respond("dune", found("dune", movies = listOf(dune)))

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            viewModel.onClear()
            val state = expectMostRecentItem()

            assertEquals("", state.query)
            assertEquals(SearchContent.Idle, state.content)
        }
    }

    @Test
    fun `a result of an older query is not shown as the answer to the new one`() = runTest {
        repository.respond("dun", found("dun", movies = listOf(dune)))
        repository.respond("dune", found("dune", isSearching = true))

        viewModel.state.test {
            viewModel.onQueryChange("dun")
            viewModel.onQueryChange("dune")

            assertEquals(SearchContent.Searching, expectMostRecentItem().content)
        }
    }

    @Test
    fun `submitting a query remembers it, newest first, once`() = runTest {
        viewModel.state.test {
            viewModel.onQueryChange("dune")
            viewModel.onSubmit()
            viewModel.onQueryChange("arrival")
            viewModel.onSubmit()
            viewModel.onRecent("dune")

            assertEquals(listOf("dune", "arrival"), expectMostRecentItem().recent)
        }
    }

    @Test
    fun `a recent search fills the field and can be forgotten or all cleared`() = runTest {
        repository.remember("dune")
        repository.remember("arrival")

        viewModel.state.test {
            viewModel.onRecent("dune")
            assertEquals("dune", expectMostRecentItem().query)

            viewModel.onForgetRecent("arrival")
            assertEquals(listOf("dune"), expectMostRecentItem().recent)

            viewModel.onClearRecent()
            assertEquals(emptyList<String>(), expectMostRecentItem().recent)
        }
    }

    @Test
    fun `opening a result remembers the query that found it`() = runTest {
        viewModel.state.test {
            viewModel.onQueryChange("dune")
            viewModel.onOpenResult()

            assertEquals(listOf("dune"), expectMostRecentItem().recent)
        }
    }

    @Test
    fun `the top result gets its still and logo when its detail arrives`() = runTest {
        repository.respond("dune", found("dune", movies = listOf(dune)))
        meta.respond(
            ContentType.Movie,
            "tt1",
            Outcome.Success(
                metaDetail("tt1", "Dune")
                    .copy(background = "https://img.example.net/bg.jpg", logo = "https://img.example.net/dark-logo.png")
            ),
        )
        darkLogos += "https://img.example.net/dark-logo.png"

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            val top = (expectMostRecentItem().content as SearchContent.Found).top!!

            assertEquals("https://img.example.net/bg.jpg", top.backdrop)
            assertEquals("https://img.example.net/dark-logo.png", top.logo)
            assertEquals(true, top.logoIsDark)
        }
    }

    @Test
    fun `until the detail arrives, or when no add-on has one, the poster stands in and there is no logo`() = runTest {
        repository.respond("dune", found("dune", movies = listOf(dune)))

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            val top = (expectMostRecentItem().content as SearchContent.Found).top!!

            assertEquals(dune.poster, top.backdrop)
            assertEquals(null, top.logo)
        }
    }

    @Test
    fun `the top result says how long it runs once its detail arrives`() = runTest {
        repository.respond("dune", found("dune", movies = listOf(dune)))
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1", "Dune").copy(runtime = "167 min")))

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            val top = (expectMostRecentItem().content as SearchContent.Found).top!!

            assertEquals("2 h 47 min", top.runtime)
        }
    }

    @Test
    fun `the top result goes into My List and comes out of it, and says so`() = runTest {
        repository.respond("dune", found("dune", movies = listOf(dune)))

        viewModel.state.test {
            viewModel.onQueryChange("dune")
            assertEquals(false, (expectMostRecentItem().content as SearchContent.Found).top!!.onList)

            viewModel.onToggleTopList()
            assertEquals(true, (expectMostRecentItem().content as SearchContent.Found).top!!.onList)
            assertEquals(listOf("tt1"), watchlist.items.first().map { it.id })

            viewModel.onToggleTopList()
            assertEquals(false, (expectMostRecentItem().content as SearchContent.Found).top!!.onList)
            assertEquals(emptyList<String>(), watchlist.items.first().map { it.id })
        }
    }

    @Test
    fun `a search found counts its movies and series together`() {
        val content =
            SearchContent.Found(
                null,
                persistentListOf(dune),
                persistentListOf(severance),
                persistentListOf(),
                isSearching = false,
            )

        assertEquals(2, content.count)
    }
}
