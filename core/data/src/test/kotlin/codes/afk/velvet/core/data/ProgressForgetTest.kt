package codes.afk.velvet.core.data

import app.cash.turbine.test
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The two things the long-press menu needs of the progress store: the title's latest video, and forgetting one. */
@RunWith(RobolectricTestRunner::class)
class ProgressForgetTest {
    private val harness = Harness()
    private lateinit var progress: DefaultProgressRepository
    private val show = watchedTitle("tt5", ContentType.Series)

    @Before
    fun setUp() {
        progress = DefaultProgressRepository(harness.database.progress, harness.clock)
    }

    @After fun tearDown() = harness.stop()

    @Test
    fun `the latest video of a title is the one played last, whatever its state`() = runBlocking {
        progress.record("tt5:1:1", show, 50.minutes, 50.minutes)
        harness.clock.advanceBy(1.minutes)
        progress.record("tt5:1:2", show, 10.minutes, 50.minutes)
        progress.record("tt9:1:1", watchedTitle("tt9", ContentType.Series), 1.minutes, 50.minutes)

        progress.latest(ContentType.Series, "tt5").test {
            assertEquals("tt5:1:2", awaitItem()?.videoId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a title never played has no latest video`() = runBlocking {
        progress.latest(ContentType.Movie, "tt1").test {
            assertNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `forgetting a video takes it out of continue watching and the watched list`() = runBlocking {
        progress.record("tt1", watchedTitle("tt1"), 10.minutes, 100.minutes)
        progress.record("tt2", watchedTitle("tt2"), 99.minutes, 100.minutes)

        assertSuccess(progress.forget("tt1"))
        assertSuccess(progress.forget("tt2"))

        progress.continueWatching().test {
            assertEquals(emptyList<Any>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        progress.watched().test {
            assertEquals(emptyList<Any>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `forgetting an episode leaves the one before it as it was`() = runBlocking {
        progress.record("tt5:1:1", show, 50.minutes, 50.minutes)
        harness.clock.advanceBy(1.minutes)
        progress.record("tt5:1:2", show, 10.minutes, 50.minutes)

        progress.forget("tt5:1:2")

        progress.continueWatching().test {
            assertEquals(emptyList<Any>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        progress.watched().test {
            assertEquals(listOf("tt5:1:1"), awaitItem().map { it.videoId })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `forgetting a video that was never played succeeds`() = runBlocking { assertSuccess(progress.forget("nope")) }
}
