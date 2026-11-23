package codes.afk.velvet.core.data

import app.cash.turbine.test
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Real in-memory Room, a fixed clock. The watchlist and progress never touch the network. */
@RunWith(RobolectricTestRunner::class)
class UserRepositoriesTest {
    private val harness = Harness()
    private lateinit var watchlist: DefaultWatchlistRepository
    private lateinit var progress: DefaultProgressRepository

    @Before
    fun setUp() {
        watchlist = DefaultWatchlistRepository(harness.database.watchlist, harness.clock)
        progress = DefaultProgressRepository(harness.database.progress, harness.clock)
    }

    @After fun tearDown() = harness.stop()

    private fun series(id: String) = watchedTitle(id, ContentType.Series)

    @Test
    fun `adding stamps the title with the clock and lists it with its card data`() = runBlocking {
        assertSuccess(watchlist.add(watchedTitle("tt1")))

        watchlist.items.test {
            val item = awaitItem().single()
            assertEquals(watchedTitle("tt1").name, item.name)
            assertEquals(watchedTitle("tt1").poster, item.poster)
            assertEquals(harness.clock.instant(), item.addedAt)
        }
    }

    @Test
    fun `the watchlist lists the most recently added first, and adding again moves it up`() = runBlocking {
        watchlist.add(watchedTitle("tt1"))
        harness.clock.advanceBy(1.minutes)
        watchlist.add(watchedTitle("tt2"))
        harness.clock.advanceBy(1.minutes)
        watchlist.add(watchedTitle("tt1"))

        watchlist.items.test { assertEquals(listOf("tt1", "tt2"), awaitItem().map { it.id }) }
    }

    @Test
    fun `whether a title is on the watchlist follows adding and removing it`() = runBlocking {
        watchlist.isOnWatchlist(ContentType.Movie, "tt1").test {
            assertEquals(false, awaitItem())

            watchlist.add(watchedTitle("tt1"))
            assertEquals(true, awaitItem())

            assertSuccess(watchlist.remove(ContentType.Movie, "tt1"))
            assertEquals(false, awaitItem())
        }
    }

    @Test
    fun `removing a title that is not on the watchlist succeeds`() = runBlocking {
        assertSuccess(watchlist.remove(ContentType.Movie, "nope"))
    }

    @Test
    fun `watched lists the titles finished, and continue watching leaves exactly those out`() = runBlocking {
        progress.record("tt1", watchedTitle("tt1"), 95.minutes, 100.minutes)
        progress.record("tt2", watchedTitle("tt2"), 50.minutes, 100.minutes)

        progress.watched().test { assertEquals(listOf("tt1"), awaitItem().map { it.videoId }) }
        progress.continueWatching().test { assertEquals(listOf("tt2"), awaitItem().map { it.videoId }) }
    }

    @Test
    fun `recording stamps the progress with the clock`() = runBlocking {
        assertSuccess(progress.record("tt1", watchedTitle("tt1"), 20.minutes, 100.minutes))

        progress.progress("tt1").test {
            val saved = checkNotNull(awaitItem())
            assertEquals(20.minutes, saved.position)
            assertEquals(100.minutes, saved.duration)
            assertEquals(harness.clock.instant(), saved.updatedAt)
        }
    }

    @Test
    fun `a title's progress is every video of it the user played, following new positions`() = runBlocking {
        progress.record("tt1:1:1", series("tt1"), 45.minutes, 50.minutes)
        progress.record("tt2:1:1", series("tt2"), 10.minutes, 50.minutes)

        progress.titleProgress(ContentType.Series, "tt1").test {
            assertEquals(listOf("tt1:1:1"), awaitItem().map { it.videoId })
            progress.record("tt1:1:2", series("tt1"), 5.minutes, 50.minutes)
            assertEquals(listOf("tt1:1:1", "tt1:1:2"), awaitItem().map { it.videoId }.sorted())
        }
    }

    @Test
    fun `progress of a video never played is null`() = runBlocking {
        progress.progress("tt404").test { assertNull(awaitItem()) }
    }

    @Test
    fun `continue watching lists the most recently watched first, one entry per series`() = runBlocking {
        progress.record("tt1:1:1", series("tt1"), 10.minutes, 50.minutes)
        harness.clock.advanceBy(1.minutes)
        progress.record("tt2", watchedTitle("tt2"), 10.minutes, 100.minutes)
        harness.clock.advanceBy(1.minutes)
        progress.record("tt1:1:2", series("tt1"), 5.minutes, 50.minutes)

        progress.continueWatching().test { assertEquals(listOf("tt1:1:2", "tt2"), awaitItem().map { it.videoId }) }
    }

    @Test
    fun `a video watched to the end leaves continue watching`() = runBlocking {
        progress.record("tt1", watchedTitle("tt1"), 95.minutes, 100.minutes)
        progress.record("tt2", watchedTitle("tt2"), 50.minutes, 100.minutes)

        progress.continueWatching().test { assertEquals(listOf("tt2"), awaitItem().map { it.videoId }) }
    }

    @Test
    fun `continue watching is limited`() = runBlocking {
        listOf("tt1", "tt2", "tt3").forEach {
            progress.record(it, watchedTitle(it), 10.minutes, 100.minutes)
            harness.clock.advanceBy(1.minutes)
        }

        progress.continueWatching(limit = 2).test { assertEquals(listOf("tt3", "tt2"), awaitItem().map { it.videoId }) }
    }

    @Test
    fun `a negative position or duration is recorded as zero`() = runBlocking {
        progress.record("tt1", watchedTitle("tt1"), (-5).minutes, Duration.ZERO - 1.minutes)

        progress.progress("tt1").test {
            val saved = checkNotNull(awaitItem())
            assertEquals(Duration.ZERO, saved.position)
            assertEquals(Duration.ZERO, saved.duration)
        }
    }
}
