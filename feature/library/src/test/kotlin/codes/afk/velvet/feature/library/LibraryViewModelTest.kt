package codes.afk.velvet.feature.library

import app.cash.turbine.test
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.NewEpisodeChecker
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FakeTitleArtRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class LibraryViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val clock = FixedClock()
    private val watchlist = FakeWatchlistRepository(clock)
    private val progress = FakeProgressRepository(clock)
    private val meta = FakeMetaRepository()
    private val viewModel by lazy {
        LibraryViewModel(
            watchlist,
            progress,
            NewEpisodeChecker(meta, clock),
            meta,
            FakeTitleArtRepository(),
            CardActions(progress, watchlist, meta, clock),
        )
    }

    private fun series(id: String) = watchedTitle(id, ContentType.Series)

    private fun loaded(state: LibraryUiState) = (state.content as LibraryContent.Loaded).posters.toList()

    private suspend fun add(id: String, type: ContentType = ContentType.Movie) {
        watchlist.add(watchedTitle(id, type))
        clock.advanceBy(1.minutes)
    }

    private suspend fun watch(
        videoId: String,
        minutes: Int,
        of: Int = 100,
        title: String = videoId.substringBefore(':'),
    ) {
        progress.record(videoId, series(title), minutes.minutes, of.minutes)
        clock.advanceBy(1.minutes)
    }

    @Test
    fun `before anything is read the screen is loading`() = runTest {
        assertEquals(LibraryContent.Loading, LibraryUiState().content)
    }

    @Test
    fun `the watchlist is the first list, newest first, with counts for all three`() = runTest {
        add("tt1")
        add("tt2")
        progress.record("tt3", watchedTitle("tt3"), 10.minutes, 100.minutes)
        progress.record("tt4", watchedTitle("tt4"), 95.minutes, 100.minutes)
        progress.record("tt5", watchedTitle("tt5"), 96.minutes, 100.minutes)

        viewModel.state.test {
            val state = expectMostRecentItem()

            assertEquals(LibraryList.Watchlist, state.list)
            assertEquals(listOf("tt2", "tt1"), loaded(state).map { it.id })
            assertEquals(LibraryCounts(watchlist = 2, continueWatching = 1, watched = 2), state.counts)
        }
    }

    @Test
    fun `continue shows how far the viewer got and the video to resume`() = runTest {
        progress.record("tt1", watchedTitle("tt1"), 25.minutes, 100.minutes)

        viewModel.onSelectList(LibraryList.Continue)

        viewModel.state.test {
            val poster = loaded(expectMostRecentItem()).single()

            assertEquals(0.25f, poster.tags.progress!!, 0.001f)
            assertEquals("tt1", poster.videoId)
            assertEquals(false, poster.tags.watched)
        }
    }

    @Test
    fun `a video of unknown length has no progress to show`() = runTest {
        progress.record("tt1", watchedTitle("tt1"), 25.minutes, 0.minutes)

        viewModel.onSelectList(LibraryList.Continue)

        viewModel.state.test { assertEquals(null, loaded(expectMostRecentItem()).single().tags.progress) }
    }

    @Test
    fun `watched titles carry the tick`() = runTest {
        progress.record("tt1", watchedTitle("tt1"), 95.minutes, 100.minutes)

        viewModel.onSelectList(LibraryList.Watched)

        viewModel.state.test { assertEquals(true, loaded(expectMostRecentItem()).single().tags.watched) }
    }

    @Test
    fun `an episode that is out after the last one watched tags the series`() = runTest {
        val out = clock.instant().minusSeconds(86_400)
        val detail =
            metaDetail("tt1", type = ContentType.Series)
                .copy(
                    videos =
                        listOf(
                            Video("tt1:1:1", "A", 1, 1, out, null, null),
                            Video("tt1:1:2", "B", 1, 2, out, null, null),
                        )
                )
        meta.respond(ContentType.Series, "tt1", Outcome.Success(detail))
        watch("tt1:1:1", 30)
        watch("tt2:1:1", 30)

        viewModel.onSelectList(LibraryList.Continue)

        viewModel.state.test {
            val posters = loaded(expectMostRecentItem()).associateBy { it.id }

            assertEquals(true, posters.getValue("tt1").tags.newEpisode)
            assertEquals(false, posters.getValue("tt2").tags.newEpisode)
        }
    }

    @Test
    fun `no tag is claimed for a series whose episodes are not known`() = runTest {
        watch("tt1:1:1", 30)

        viewModel.onSelectList(LibraryList.Continue)

        viewModel.state.test { assertEquals(false, loaded(expectMostRecentItem()).single().tags.newEpisode) }
    }

    @Test
    fun `the filter keeps movies or series, and the counts stay whole`() = runTest {
        add("tt1")
        add("tt2", ContentType.Series)

        viewModel.onSelectFilter(LibraryFilter.Series)

        viewModel.state.test {
            val state = expectMostRecentItem()

            assertEquals(listOf("tt2"), loaded(state).map { it.id })
            assertEquals(2, state.counts.watchlist)
        }
    }

    @Test
    fun `sorting by title ignores case and accents`() = runTest {
        watchlist.add(watchedTitle("tt1").copy(name = "zone"))
        watchlist.add(watchedTitle("tt2").copy(name = "Shogun"))
        watchlist.add(watchedTitle("tt3").copy(name = "Anatomy"))
        watchlist.add(watchedTitle("tt4").copy(name = "Shōgun 2"))

        viewModel.onSelectSort(LibrarySort.Title)

        viewModel.state.test {
            assertEquals(
                listOf("Anatomy", "Shogun", "Shōgun 2", "zone"),
                loaded(expectMostRecentItem()).map { it.name },
            )
        }
    }

    @Test
    fun `an empty list says which list, and whether the filter is what emptied it`() = runTest {
        viewModel.state.test {
            assertEquals(LibraryContent.Empty(LibraryList.Watchlist, filtered = false), expectMostRecentItem().content)

            add("tt1")
            viewModel.onSelectFilter(LibraryFilter.Series)
            assertEquals(LibraryContent.Empty(LibraryList.Watchlist, filtered = true), expectMostRecentItem().content)
        }
    }

    @Test
    fun `removing from the watchlist takes the title off the list`() = runTest {
        add("tt1")
        add("tt2")

        viewModel.state.test {
            val poster = loaded(expectMostRecentItem()).first { it.id == "tt1" }

            viewModel.onRemoveFromWatchlist(poster)

            assertEquals(listOf("tt2"), loaded(expectMostRecentItem()).map { it.id })
        }
        assertTrue(watchlist.items.first().none { it.id == "tt1" })
    }

    @Test
    fun `sorting by recently watched puts what was watched last first and the never watched last`() = runTest {
        add("tt1")
        add("tt2")
        add("tt3")
        progress.record("tt1", watchedTitle("tt1"), 10.minutes, 100.minutes)
        clock.advanceBy(1.minutes)
        progress.record("tt3", watchedTitle("tt3"), 10.minutes, 100.minutes)

        viewModel.onSelectSort(LibrarySort.Watched)

        viewModel.state.test { assertEquals(listOf("tt3", "tt1", "tt2"), loaded(expectMostRecentItem()).map { it.id }) }
    }

    @Test
    fun `the order cycles through those the list offers`() = runTest {
        viewModel.state.test {
            assertEquals(LibrarySort.Added, expectMostRecentItem().sort)
            viewModel.onNextSort()
            assertEquals(LibrarySort.Title, expectMostRecentItem().sort)
            viewModel.onNextSort()
            assertEquals(LibrarySort.Watched, expectMostRecentItem().sort)
            viewModel.onNextSort()
            assertEquals(LibrarySort.Added, expectMostRecentItem().sort)
        }
    }

    @Test
    fun `a list that was only watched does not offer recently added, and moving to it changes that order`() = runTest {
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onSelectList(LibraryList.Continue)
            assertEquals(LibrarySort.Watched, expectMostRecentItem().sort)

            viewModel.onSelectSort(LibrarySort.Added)
            assertEquals(LibrarySort.Watched, viewModel.state.value.sort)
            viewModel.onNextSort()
            assertEquals(LibrarySort.Title, expectMostRecentItem().sort)
            viewModel.onNextSort()
            assertEquals(LibrarySort.Watched, expectMostRecentItem().sort)
        }
    }

    @Test
    fun `the filter and the sort work together`() = runTest {
        add("tt1")
        add("tt2", ContentType.Series)
        add("tt3", ContentType.Series)
        viewModel.onSelectFilter(LibraryFilter.Series)
        viewModel.onSelectSort(LibrarySort.Title)

        viewModel.state.test {
            assertEquals(listOf("Title tt2", "Title tt3"), loaded(expectMostRecentItem()).map { it.name })
        }
    }

    @Test
    fun `long-pressing on the continue list offers removing it from there, on the watchlist not`() = runTest {
        add("tt1")
        watch("tt9", 10)
        viewModel.state.test {
            val onList = loaded(expectMostRecentItem()).first()
            viewModel.menu.open(onList.toSubject(inContinue = false))
            assertTrue(expectMostRecentItem().menu!!.actions.none { it is CardAction.RemoveFromContinue })
            viewModel.menu.dismiss()
            expectMostRecentItem()

            viewModel.onSelectList(LibraryList.Continue)
            val continuing = loaded(expectMostRecentItem()).first()
            viewModel.menu.open(continuing.toSubject(inContinue = true))

            assertTrue(expectMostRecentItem().menu!!.actions.any { it is CardAction.RemoveFromContinue })
        }
    }

    @Test
    fun `marking watched from the menu moves the title to the watched list`() = runTest {
        watch("tt9", 10)
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onSelectList(LibraryList.Continue)
            viewModel.menu.open(loaded(expectMostRecentItem()).first().toSubject(inContinue = true))
            val mark = expectMostRecentItem().menu!!.actions.filterIsInstance<CardAction.MarkWatched>().single()

            viewModel.menu.choose(mark)

            assertEquals(1, expectMostRecentItem().counts.watched)
        }
    }

    @Test
    fun `a series on My List carries the tag when an episode is out after the last one watched`() = runTest {
        val out = clock.instant().minusSeconds(86_400)
        val detail =
            metaDetail("tt1", type = ContentType.Series)
                .copy(
                    videos =
                        listOf(
                            Video("tt1:1:1", "A", 1, 1, out, null, null),
                            Video("tt1:1:2", "B", 1, 2, out, null, null),
                        )
                )
        meta.respond(ContentType.Series, "tt1", Outcome.Success(detail))
        add("tt1", ContentType.Series)
        add("tt2", ContentType.Series)
        watch("tt1:1:1", 30)

        viewModel.state.test {
            val posters = loaded(expectMostRecentItem()).associateBy { it.id }

            assertEquals(true, posters.getValue("tt1").tags.newEpisode)
            assertEquals(false, posters.getValue("tt2").tags.newEpisode)
        }
    }

    @Test
    fun `Continue Watching shows what is in progress, with the episode's still once the detail is known`() = runTest {
        val detail =
            metaDetail("tt1", type = ContentType.Series)
                .copy(videos = listOf(Video("tt1:2:3", "C", 2, 3, null, "https://img.example.net/still.jpg", null)))
        meta.respond(ContentType.Series, "tt1", Outcome.Success(detail))
        watch("tt1:2:3", 30)
        progress.record("tt7", watchedTitle("tt7"), 10.minutes, 100.minutes)
        clock.advanceBy(1.minutes)

        viewModel.state.test {
            val cards = expectMostRecentItem().continueWatching

            assertEquals(listOf("tt7", "tt1:2:3"), cards.map { it.videoId })
            assertEquals("https://img.example.net/still.jpg", cards.last().artwork)
            assertEquals("S2 · E3 · 1 h 10 min left", cards.last().label)
        }
    }

    @Test
    fun `the filter keeps Continue Watching to the same kind`() = runTest {
        watch("tt1:2:3", 30)
        progress.record("tt7", watchedTitle("tt7"), 10.minutes, 100.minutes)

        viewModel.onSelectFilter(LibraryFilter.Series)

        viewModel.state.test {
            assertEquals(listOf("tt1:2:3"), expectMostRecentItem().continueWatching.map { it.videoId })
        }
    }
}
