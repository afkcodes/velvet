package codes.afk.velvet.feature.detail

import app.cash.turbine.test
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.testing.metaPreview
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The page itself: loading, failing, the viewer's progress, My List, seasons and "More". */
class DetailPageViewModelTest : DetailViewModelTestBase() {
    @Test
    fun `the page is loading until an add-on or the cache answers`() = runTest {
        meta.respond(ContentType.Movie, "tt1")

        viewModel().state.test { assertEquals(DetailUiState.Loading, expectMostRecentItem()) }
    }

    @Test
    fun `the page shows at once, and its logo is looked at without holding it up`() = runTest {
        val looking = CompletableDeferred<Boolean>()
        logoAnswer = looking
        showing(movie())

        viewModel().state.test {
            val shown = page()
            assertNull(shown.title.logoIsDark)
            assertEquals("Dune: Part Two", shown.title.name)
            assertEquals(listOf("2024", "2 h 47 min", "Adventure"), shown.title.facts)

            looking.complete(true)

            assertEquals(true, page().title.logoIsDark)
        }
    }

    @Test
    fun `what Play plays already known to carry no badges lays the hero out with no row for them, from the start`() =
        runTest {
            quality.keep("tt1", QualitySummary(resolution = null, dynamicRange = null, audio = null, captions = false))
            showing(movie())

            viewModel().state.test {
                var first = awaitItem()
                while (first !is DetailUiState.Loaded) first = awaitItem()
                assertFalse("no row from the first state the page is shown in", first.badgeRow)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `badges not yet known keep their row, and keep it when the answer comes with none`() = runTest {
        showing(movie())
        answering("tt1", results(answered(aio), failed(torrentio)))

        viewModel().state.test {
            val shown = page()
            assertTrue("every add-on has answered, with nothing", shown.badges.isEmpty())
            assertTrue("the row stays: the words do not move for it", shown.badgeRow)
        }
    }

    @Test
    fun `badges known to be there keep their row`() = runTest {
        quality.keep("tt1", QualitySummary(Resolution.FullHd, null, null, captions = false))
        showing(movie())

        viewModel().state.test { assertTrue(page().badgeRow) }
    }

    @Test
    fun `a title no add-on has fails, and trying again asks again`() = runTest {
        meta.respond(ContentType.Movie, "tt1", failure())
        val model = viewModel()

        model.state.test {
            assertEquals(DetailUiState.Failed, expectMostRecentItem())

            showing(movie())
            model.retry()

            assertEquals("Dune: Part Two", page().title.name)
        }
    }

    @Test
    fun `a refreshed meta replaces the cached one without looking at the logo again`() = runTest {
        meta.respond(
            ContentType.Movie,
            "tt1",
            Outcome.Success(movie()),
            Outcome.Success(movie().copy(imdbRating = 8.5)),
        )

        viewModel().state.test {
            val shown = page()
            assertEquals("8.5", shown.title.rating)
            assertEquals(true, shown.title.logoIsDark)
        }
    }

    @Test
    fun `the viewer's progress decides what Play plays and follows them`() = runTest {
        showing(series())

        viewModel(ContentType.Series, "tt5").state.test {
            assertEquals(PlayUi("tt5:1:1", "Play", line = null, progress = null), page().play)

            progress.record("tt5:2:3", seriesProgress("tt5:2:3", 18.minutes).title, 18.minutes, 50.minutes)

            val resumed = page()
            assertEquals(
                PlayUi("tt5:2:3", "Resume", "Episode title 2.3 · 32 min left", 0.36f, episode = "S2 · E3"),
                resumed.play,
            )
            assertEquals(2, resumed.episodes?.season)
            assertEquals("S2 · E3 · Episode title 2.3", resumed.sources.subject)
        }
    }

    @Test
    fun `the episodes say which were watched and which is under way`() = runTest {
        showing(series())
        progress.record("tt5:2:1", seriesProgress("tt5:2:1", 49.minutes).title, 49.minutes, 50.minutes)
        progress.record("tt5:2:2", seriesProgress("tt5:2:2", 10.minutes).title, 10.minutes, 50.minutes)

        viewModel(ContentType.Series, "tt5").state.test {
            val episodes = checkNotNull(page().episodes)
            assertEquals(2, episodes.season)
            assertEquals(
                listOf(
                    EpisodeProgress.Watched,
                    EpisodeProgress.InProgress(0.2f, "40 min left"),
                    EpisodeProgress.Unwatched,
                ),
                episodes.episodes.map { it.progress },
            )
        }
    }

    @Test
    fun `choosing a season shows its episodes and keeps it`() = runTest {
        showing(series())
        val model = viewModel(ContentType.Series, "tt5")

        model.state.test {
            assertEquals(1, checkNotNull(page().episodes).season)

            model.onSeason(2)

            assertEquals(
                listOf("tt5:2:1", "tt5:2:2", "tt5:2:3"),
                checkNotNull(page().episodes).episodes.map { it.videoId },
            )
        }
    }

    @Test
    fun `My List adds the title with its card and takes it off again`() = runTest {
        showing(movie())
        val model = viewModel()

        model.state.test {
            assertFalse(page().onMyList)

            model.onAction(TitleAction.ToggleMyList)
            assertTrue(page().onMyList)
            val saved = watchlist.items.first().single()
            assertEquals("Dune: Part Two", saved.name)
            assertEquals(movie().poster, saved.poster)

            model.onAction(TitleAction.ToggleMyList)
            assertFalse(page().onMyList)
        }
    }

    @Test
    fun `marking the season shown watched marks every episode of it that is out`() = runTest {
        showing(series())
        val model = viewModel(ContentType.Series, "tt5")

        model.state.test {
            model.onSeason(2)
            val mark = page().menu.filterIsInstance<TitleAction.MarkWatched>().single()
            assertEquals(2, mark.season)

            model.onAction(mark)

            val after = page()
            assertTrue(checkNotNull(after.episodes).episodes.all { it.progress == EpisodeProgress.Watched })
            assertTrue(after.menu.none { it is TitleAction.MarkWatched })
        }
    }

    @Test
    fun `a movie shows more of its first genre, without itself`() = runTest {
        showing(movie())
        catalogs.respondGenre(
            ContentType.Movie,
            "Adventure",
            Outcome.Success(listOf(metaPreview("tt1"), metaPreview("tt7"), metaPreview("tt8"))),
        )

        viewModel().state.test {
            val more = checkNotNull(page().more)
            assertEquals("More Adventure", more.heading)
            assertEquals(listOf("tt7", "tt8"), more.titles.map { it.id })
            assertEquals("Adventure", more.seeAll.genre)
        }
        assertEquals(listOf(ContentType.Movie to "Adventure"), catalogs.genreRequests)
    }

    @Test
    fun `no catalog of the genre is no more, and a series asks for none`() = runTest {
        showing(movie())
        showing(series())

        viewModel().state.test { assertNull(page().more) }
        viewModel(ContentType.Series, "tt5").state.test { assertNull(page().more) }
        assertEquals(listOf(ContentType.Movie to "Adventure"), catalogs.genreRequests)
    }
}
