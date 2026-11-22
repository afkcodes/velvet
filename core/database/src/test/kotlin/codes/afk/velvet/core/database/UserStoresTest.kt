package codes.afk.velvet.core.database

import android.database.SQLException
import app.cash.turbine.test
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.LibraryEntry
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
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

    @Test
    fun `the library lists the most recently saved title first`() = runTest {
        database.library.put(LibraryEntry(preview("tt1"), start))
        database.library.put(LibraryEntry(preview("tt2"), start.plusSeconds(60)))
        database.library.put(LibraryEntry(preview("tt3"), start.plusSeconds(30)))

        database.library.observeAll().test {
            assertEquals(listOf("tt2", "tt3", "tt1"), awaitItem().map { it.title.id })
        }
    }

    @Test
    fun `a saved title keeps everything its card shows`() = runTest {
        val entry = LibraryEntry(preview("tt1"), start)
        database.library.put(entry)

        database.library.observeAll().test { assertEquals(listOf(entry), awaitItem()) }
    }

    @Test
    fun `saving a title again replaces it instead of duplicating it`() = runTest {
        database.library.put(LibraryEntry(preview("tt1", "Old"), start))
        database.library.put(LibraryEntry(preview("tt1", "New"), start.plusSeconds(5)))

        database.library.observeAll().test { assertEquals(listOf("New"), awaitItem().map { it.title.name }) }
    }

    @Test
    fun `whether a title is saved follows saving and removing it`() = runTest {
        database.library.observeIsSaved(ContentType.Movie, "tt1").test {
            assertEquals(false, awaitItem())

            database.library.put(LibraryEntry(preview("tt1"), start))
            assertEquals(true, awaitItem())

            database.library.remove(ContentType.Movie, "tt1")
            assertEquals(false, awaitItem())
        }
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
            room.openHelper.writableDatabase.execSQL("DROP TABLE library")

            assertThrows(SQLException::class.java) {
                runBlocking { LibraryStore(room.library()).put(LibraryEntry(preview("tt1"), start)) }
            }
            room.close()
        }
}
