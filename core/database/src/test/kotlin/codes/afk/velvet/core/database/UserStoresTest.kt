package codes.afk.velvet.core.database

import android.database.SQLException
import app.cash.turbine.test
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.WatchlistItem
import java.time.Instant
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UserStoresTest {
    private lateinit var database: VelvetDatabase
    private val start = Instant.parse("2026-11-22T10:00:00Z")

    @Before
    fun setUp() {
        database = VelvetDatabase.inMemory(context())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun progress(
        videoId: String,
        titleId: String = videoId.substringBefore(':'),
        position: Int = 10,
        duration: Int = 100,
        minutesAfterStart: Long = 0,
        type: ContentType = ContentType.Series,
    ) =
        WatchProgress(
            videoId = videoId,
            title = WatchedTitle(titleId, type, "Name of $titleId", "https://img.example.net/$titleId.jpg"),
            position = position.minutes,
            duration = duration.minutes,
            updatedAt = start.plusSeconds(minutesAfterStart * 60),
        )

    private suspend fun continueWatching(limit: Int = 20): List<String> {
        var ids = emptyList<String>()
        database.progress.observeContinueWatching(limit).test { ids = awaitItem().map { it.videoId } }
        return ids
    }

    private fun item(id: String, name: String = "Title $id", secondsAfterStart: Long = 0) =
        WatchlistItem(
            ContentType.Movie,
            id,
            name,
            "https://img.example.net/$id.jpg",
            start.plusSeconds(secondsAfterStart),
        )

    @Test
    fun `the watchlist lists the most recently added title first`() = runTest {
        database.watchlist.put(item("tt1"))
        database.watchlist.put(item("tt2", secondsAfterStart = 60))
        database.watchlist.put(item("tt3", secondsAfterStart = 30))

        database.watchlist.observeAll().test { assertEquals(listOf("tt2", "tt3", "tt1"), awaitItem().map { it.id }) }
    }

    @Test
    fun `a watchlist entry keeps everything its card shows`() = runTest {
        val entry = item("tt1")
        database.watchlist.put(entry)

        database.watchlist.observeAll().test { assertEquals(listOf(entry), awaitItem()) }
    }

    @Test
    fun `a poster-less entry round-trips`() = runTest {
        val entry = item("tt1").copy(poster = null)
        database.watchlist.put(entry)

        database.watchlist.observeAll().test { assertEquals(listOf(entry), awaitItem()) }
    }

    @Test
    fun `adding a title again replaces it instead of duplicating it`() = runTest {
        database.watchlist.put(item("tt1", "Old"))
        database.watchlist.put(item("tt1", "New", secondsAfterStart = 5))

        database.watchlist.observeAll().test { assertEquals(listOf("New"), awaitItem().map { it.name }) }
    }

    @Test
    fun `a movie and a series with the same id are two entries`() = runTest {
        database.watchlist.put(item("tt1"))
        database.watchlist.put(item("tt1").copy(type = ContentType.Series))

        database.watchlist.observeAll().test { assertEquals(2, awaitItem().size) }
    }

    @Test
    fun `whether a title is on the watchlist follows adding and removing it`() = runTest {
        database.watchlist.observeIsOnWatchlist(ContentType.Movie, "tt1").test {
            assertEquals(false, awaitItem())

            database.watchlist.put(item("tt1"))
            assertEquals(true, awaitItem())

            database.watchlist.remove(ContentType.Movie, "tt1")
            assertEquals(false, awaitItem())
        }
    }

    @Test
    fun `watched lists the titles whose latest video was finished, newest first`() = runTest {
        database.progress.put(progress("tt1", position = 95, minutesAfterStart = 0, type = ContentType.Movie))
        database.progress.put(progress("tt2", position = 50, minutesAfterStart = 5, type = ContentType.Movie))
        database.progress.put(progress("tt3:1:1", position = 10, minutesAfterStart = 1))
        database.progress.put(progress("tt3:1:2", position = 99, minutesAfterStart = 20))
        database.progress.put(
            progress("tt4", position = 5, duration = 0, minutesAfterStart = 9, type = ContentType.Movie)
        )

        database.progress.observeWatched().test {
            assertEquals(listOf("tt3:1:2", "tt1"), awaitItem().map { it.videoId })
        }
    }

    @Test
    fun `every title is in continue watching or in watched, never both`() = runTest {
        database.progress.put(progress("tt1", position = 90, type = ContentType.Movie))
        database.progress.put(progress("tt2", position = 89, type = ContentType.Movie))

        assertEquals(listOf("tt2"), continueWatching())
        database.progress.observeWatched().test { assertEquals(listOf("tt1"), awaitItem().map { it.videoId }) }
    }

    @Test
    fun `progress is found by video id`() = runTest {
        database.progress.observe("tt1:1:1").test {
            assertNull(awaitItem())

            val saved = progress("tt1:1:1", position = 25)
            database.progress.put(saved)
            assertEquals(saved, awaitItem())

            val later = progress("tt1:1:1", position = 40, minutesAfterStart = 5)
            database.progress.put(later)
            assertEquals(later, awaitItem())
        }
    }

    @Test
    fun `continue watching lists the most recently watched title first`() = runTest {
        database.progress.put(progress("tt1", minutesAfterStart = 0, type = ContentType.Movie))
        database.progress.put(progress("tt2", minutesAfterStart = 20, type = ContentType.Movie))
        database.progress.put(progress("tt3", minutesAfterStart = 10, type = ContentType.Movie))

        assertEquals(listOf("tt2", "tt3", "tt1"), continueWatching())
    }

    @Test
    fun `continue watching shows one entry per title, its latest episode`() = runTest {
        database.progress.put(progress("tt1:1:1", minutesAfterStart = 0))
        database.progress.put(progress("tt1:1:2", minutesAfterStart = 30))
        database.progress.put(progress("tt2:1:1", minutesAfterStart = 10))

        assertEquals(listOf("tt1:1:2", "tt2:1:1"), continueWatching())
    }

    @Test
    fun `a title's progress lists each of its videos and nothing of other titles or types`() = runTest {
        database.progress.put(progress("tt1:1:1"))
        database.progress.put(progress("tt1:1:2", position = 100))
        database.progress.put(progress("tt2:1:1"))
        database.progress.put(progress("tt1", type = ContentType.Movie))

        database.progress.observeTitle(ContentType.Series, "tt1").test {
            assertEquals(listOf("tt1:1:1", "tt1:1:2"), awaitItem().map { it.videoId }.sorted())
        }
        database.progress.observeTitle(ContentType.Series, "tt9").test { assertEquals(emptyList<Any>(), awaitItem()) }
    }

    @Test
    fun `a title's progress follows new positions`() = runTest {
        database.progress.observeTitle(ContentType.Series, "tt1").test {
            assertEquals(emptyList<Any>(), awaitItem())
            database.progress.put(progress("tt1:1:1", position = 30))
            assertEquals(30.minutes, awaitItem().single().position)
        }
    }

    @Test
    fun `episodes watched at the same moment give a stable answer`() = runTest {
        database.progress.put(progress("tt1:1:1", minutesAfterStart = 5))
        database.progress.put(progress("tt1:1:2", minutesAfterStart = 5))

        assertEquals(listOf("tt1:1:2"), continueWatching())
    }

    @Test
    fun `a video watched to the end leaves continue watching`() = runTest {
        database.progress.put(progress("tt1", position = 89, duration = 100, type = ContentType.Movie))
        database.progress.put(progress("tt2", position = 90, duration = 100, type = ContentType.Movie))
        database.progress.put(progress("tt3", position = 100, duration = 100, type = ContentType.Movie))

        assertEquals(listOf("tt1"), continueWatching())
    }

    @Test
    fun `a title whose latest episode is finished is finished even if an older one is not`() = runTest {
        database.progress.put(progress("tt1:1:1", position = 10, minutesAfterStart = 0))
        database.progress.put(progress("tt1:1:2", position = 99, minutesAfterStart = 30))

        assertEquals(emptyList<String>(), continueWatching())
    }

    @Test
    fun `a video of unknown duration stays in continue watching`() = runTest {
        database.progress.put(progress("tt1", position = 12, duration = 0, type = ContentType.Movie))

        assertEquals(listOf("tt1"), continueWatching())
    }

    @Test
    fun `continue watching is limited`() = runTest {
        repeat(5) {
            database.progress.put(progress("tt$it", minutesAfterStart = it.toLong(), type = ContentType.Movie))
        }

        assertEquals(listOf("tt4", "tt3"), continueWatching(limit = 2))
    }

    @Test
    fun `a write the database can't do throws the sqlite exception the repositories turn into a storage error`() =
        runTest {
            val room = inMemoryRoom()
            room.openHelper.writableDatabase.execSQL("DROP TABLE watchlist")

            assertThrows(SQLException::class.java) {
                runBlocking { WatchlistStore(room.watchlist()).put(item("tt1")) }
            }
            room.close()
        }
}
