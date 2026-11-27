package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.Chapter
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.testing.report
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The video's chapters: listed for the screens, followed by the playhead, jumped to, and counted in the stats. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy
internal class PlayerChaptersTest : PlayerViewModelTestBase() {
    private val chapters =
        listOf(Chapter(0, "Previously"), Chapter(90_000, "Opening"), Chapter(600_000), Chapter(3_600_000, "Credits"))

    private fun playingWithChapters(positionMs: Long, list: List<Chapter> = chapters) {
        controller.positionMs = positionMs
        controller.report(PlayerState(PlaybackStatus.Playing, durationMs = 4_000_000, chapters = list))
    }

    /** One more look at the playhead: the tick due at the end of the wait is run too. */
    private fun TestScope.nextLook() = testScheduler.advanceTimeBy(CHAPTER_TICK_MILLIS + 1)

    // --- next and previous ----------------------------------------------------------------------------------------

    @Test
    fun `next goes to the start of the chapter after the playhead, and nowhere from the last`() {
        assertEquals(90_000L, nextChapterStart(chapters, 0))
        assertEquals(600_000L, nextChapterStart(chapters, 90_000))
        assertEquals(3_600_000L, nextChapterStart(chapters, 700_000))
        assertNull(nextChapterStart(chapters, 3_600_000))
        assertNull(nextChapterStart(emptyList(), 0))
    }

    @Test
    fun `previous goes back to the start of the chapter playing, or within its first seconds to the one before`() {
        assertEquals(600_000L, previousChapterStart(chapters, 700_000))
        assertEquals(90_000L, previousChapterStart(chapters, 600_000 + CHAPTER_RESTART_MS - 1))
        assertEquals(600_000L, previousChapterStart(chapters, 600_000 + CHAPTER_RESTART_MS))
        assertEquals(0L, previousChapterStart(chapters, 1_000))
        // Before a first chapter that starts late, the film's start.
        assertEquals(0L, previousChapterStart(listOf(Chapter(30_000, "Late")), 20_000))
        assertNull(previousChapterStart(emptyList(), 50_000))
    }

    @Test
    fun `the screens list each chapter with its start as a time, an unnamed one left unnamed`() {
        assertEquals(
            persistentListOf(
                ChapterUi(0, "0:00", "Previously"),
                ChapterUi(90_000, "1:30", "Opening"),
                ChapterUi(600_000, "10:00", null),
                ChapterUi(3_600_000, "1:00:00", "Credits"),
            ),
            chapterRowsOf(chapters),
        )
    }

    // --- the screen's state ---------------------------------------------------------------------------------------

    @Test
    fun `the chapters reach the screen with the one the playhead is in, which follows it`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            playingWithChapters(positionMs = 30_000)
            nextLook()
            assertEquals(ChaptersUi(chapterRowsOf(chapters), current = 0), expectMostRecentItem().chapters)

            controller.positionMs = 700_000
            nextLook()
            assertEquals(2, expectMostRecentItem().chapters.current)

            // New media without chapters: the list goes, and so does the current one.
            controller.report(PlayerState(PlaybackStatus.Buffering(0)))
            nextLook()
            assertEquals(ChaptersUi(), expectMostRecentItem().chapters)
        }
    }

    @Test
    fun `before the first chapter none is current`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            playingWithChapters(positionMs = 5_000, list = listOf(Chapter(60_000, "Late")))
            nextLook()
            val chapters = expectMostRecentItem().chapters
            assertEquals(1, chapters.list.size)
            assertNull(chapters.current)
        }
    }

    // --- jumping --------------------------------------------------------------------------------------------------

    @Test
    fun `a chapter chosen from the list plays from its start, and the list goes`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            playingWithChapters(positionMs = 30_000)
            model.controls.onOpenPanel(PlayerPanel.Chapters)

            model.transport.onChapter(ChapterJump.To(2))

            assertEquals("seekTo(600000)", controller.commands.last())
            assertEquals(PlayerPanel.None, expectMostRecentItem().panel)
        }
    }

    @Test
    fun `next and previous jump between the chapters from where the film is`() = runPlayerTest {
        choose()
        val model = viewModel()
        playingWithChapters(positionMs = 100_000)

        model.transport.onChapter(ChapterJump.Next)
        assertEquals("seekTo(600000)", controller.commands.last())

        model.transport.onChapter(ChapterJump.Previous)
        assertEquals("seekTo(90000)", controller.commands.last())

        controller.positionMs = 3_700_000
        val before = controller.commands.size
        model.transport.onChapter(ChapterJump.Next)
        model.transport.onChapter(ChapterJump.To(9))
        assertEquals(before, controller.commands.size)
    }

    @Test
    fun `a locked screen jumps nowhere`() = runPlayerTest {
        choose()
        val model = viewModel()
        playingWithChapters(positionMs = 100_000)
        model.controls.onLock()
        val before = controller.commands.toList()

        model.transport.onChapter(ChapterJump.Next)
        model.transport.onChapter(ChapterJump.Previous)
        model.transport.onChapter(ChapterJump.To(0))

        assertEquals(before, controller.commands)
    }

    // --- the stats ------------------------------------------------------------------------------------------------

    @Test
    fun `the source counts the file's chapters, and says nothing of a file without them`() {
        assertEquals("12", statsOf(PlaybackDiagnostics(), StatsContext(chapters = 12)).section("Source")["Chapters"])
        assertNull(statsOf(PlaybackDiagnostics(), StatsContext(durationMs = 1_000)).section("Source")["Chapters"])
    }

    @Test
    fun `the stats overlay counts the chapters of the video playing`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            playingWithChapters(positionMs = 0)
            controller.diagnosticsNow = diagnostics
            model.controls.onToggleStats()

            assertEquals("4", expectMostRecentItem().stats?.toList()?.section("Source")?.get("Chapters"))
        }
    }
}
