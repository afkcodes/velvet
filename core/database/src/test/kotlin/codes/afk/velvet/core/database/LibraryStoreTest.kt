package codes.afk.velvet.core.database

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.WatchlistItem
import java.time.Instant
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LibraryStoreTest {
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

    private fun item(id: String, poster: String? = "https://img.example.net/$id.jpg") =
        WatchlistItem(ContentType.Movie, id, "Name of $id", poster, start.plusSeconds(id.length.toLong()))

    private fun progress(videoId: String, position: Int) =
        WatchProgress(
            videoId = videoId,
            title = WatchedTitle(videoId.substringBefore(':'), ContentType.Series, "Severance", null),
            position = position.minutes,
            duration = 50.minutes,
            updatedAt = start.plusSeconds(position.toLong()),
        )

    @Test
    fun `everything the screens wrote reads back whole`() = runTest {
        database.watchlist.put(item("tt1"))
        database.watchlist.put(item("tt22", poster = null))
        database.progress.put(progress("tt9:1:1", position = 12))

        assertEquals(setOf(item("tt1"), item("tt22", poster = null)), database.library.watchlist().toSet())
        assertEquals(listOf(progress("tt9:1:1", position = 12)), database.library.progress())
    }

    @Test
    fun `replacing drops every row there was and keeps exactly what was given`() = runTest {
        database.watchlist.put(item("tt1"))
        database.progress.put(progress("tt9:1:1", position = 12))
        database.progress.put(progress("tt9:1:2", position = 3))

        database.library.replace(listOf(item("tt5")), listOf(progress("tt7:2:4", position = 30)))

        assertEquals(listOf(item("tt5")), database.watchlist.observeAll().first())
        assertEquals(listOf(progress("tt7:2:4", position = 30)), database.library.progress())
        assertEquals(null, database.progress.observe("tt9:1:1").first())
    }

    @Test
    fun `replacing with nothing empties both tables`() = runTest {
        database.watchlist.put(item("tt1"))
        database.progress.put(progress("tt9:1:1", position = 12))

        database.library.replace(emptyList(), emptyList())

        assertEquals(emptyList<WatchlistItem>(), database.library.watchlist())
        assertEquals(emptyList<WatchProgress>(), database.library.progress())
    }
}
