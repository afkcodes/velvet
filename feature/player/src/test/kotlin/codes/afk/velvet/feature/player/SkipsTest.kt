package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.IntroTimings
import codes.afk.velvet.core.model.SkipSpan
import codes.afk.velvet.core.playback.Chapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Skip intro and skip recap from the container's chapters: which chapters, and when the playhead is in one. */
class SkipsTest {
    @Test
    fun `intro, opening, opening credits and OP name an intro, in any case`() {
        listOf("Intro", "INTRO", "Opening", "Opening Credits", "OP", "op", "Episode 3 - Intro", "OP: Brave Shine")
            .forEach { assertEquals(it, SkipKind.Intro, skipKindOf(it)) }
    }

    @Test
    fun `recap and previously name a recap`() {
        listOf("Recap", "recap", "Previously", "Previously on Severance", "Last time: Recap").forEach {
            assertEquals(it, SkipKind.Recap, skipKindOf(it))
        }
    }

    @Test
    fun `only whole words count, and the credits and the story are never skipped`() {
        listOf("Introduction", "Operation", "Opera", "Topic", "Chapter 1", "End Credits", "Recapture", "Prologue", "")
            .forEach { assertNull(it, skipKindOf(it)) }
    }

    @Test
    fun `a part runs until the next chapter starts, the last one until the end`() {
        val chapters =
            listOf(
                Chapter("Previously on", 0),
                Chapter("Cold open", 60_000),
                Chapter("Opening", 180_000),
                Chapter("Part 1", 270_000),
                Chapter("Intro", 3_000_000),
            )

        assertEquals(
            listOf(
                SkipWindow(SkipKind.Recap, 0, 60_000),
                SkipWindow(SkipKind.Intro, 180_000, 270_000),
                SkipWindow(SkipKind.Intro, 3_000_000, 3_100_000),
            ),
            skipWindowsOf(chapters, durationMs = 3_100_000),
        )
    }

    @Test
    fun `a last chapter of a length not known yet, or of none, has nothing to skip`() {
        assertEquals(emptyList<SkipWindow>(), skipWindowsOf(listOf(Chapter("Intro", 5_000)), durationMs = null))
        assertEquals(
            emptyList<SkipWindow>(),
            skipWindowsOf(listOf(Chapter("Intro", 5_000), Chapter("Story", 5_000)), durationMs = 60_000),
        )
    }

    @Test
    fun `a video without chapters has nothing to skip`() {
        assertEquals(emptyList<SkipWindow>(), skipWindowsOf(emptyList(), durationMs = 3_000_000))
    }

    @Test
    fun `the playhead is in a part from its first moment until just before the next chapter`() {
        val windows = listOf(SkipWindow(SkipKind.Recap, 0, 60_000), SkipWindow(SkipKind.Intro, 180_000, 270_000))

        assertEquals(windows[0], skipAt(windows, 0))
        assertEquals(windows[0], skipAt(windows, 59_999))
        assertNull(skipAt(windows, 60_000))
        assertNull(skipAt(windows, 179_999))
        assertEquals(windows[1], skipAt(windows, 180_000))
        assertNull(skipAt(windows, 270_000))
    }

    private val database = IntroTimings(intro = SkipSpan(60_000, 140_000), recap = SkipSpan(0, 50_000))

    @Test
    fun `without chapters the database's parts are the windows`() {
        assertEquals(
            listOf(SkipWindow(SkipKind.Recap, 0, 50_000), SkipWindow(SkipKind.Intro, 60_000, 140_000)),
            mergedSkipWindows(emptyList(), database, durationMs = 3_000_000),
        )
    }

    @Test
    fun `a kind the chapters name is theirs, and the database fills only the other`() {
        val chapters = listOf(Chapter("Opening", 90_000), Chapter("Story", 120_000))

        assertEquals(
            listOf(SkipWindow(SkipKind.Recap, 0, 50_000), SkipWindow(SkipKind.Intro, 90_000, 120_000)),
            mergedSkipWindows(chapters, database, durationMs = 3_000_000),
        )
    }

    @Test
    fun `parts that are empty, inverted or beyond the video are dropped`() {
        val bad = IntroTimings(intro = SkipSpan(100_000, 100_000), recap = SkipSpan(3_000_000, 3_200_000))

        assertEquals(emptyList<SkipWindow>(), mergedSkipWindows(emptyList(), bad, durationMs = 3_100_000))
        assertEquals(
            emptyList<SkipWindow>(),
            mergedSkipWindows(emptyList(), IntroTimings(intro = SkipSpan(500, 100)), durationMs = null),
        )
    }

    @Test
    fun `a part with no end runs to the end of the video, once it is known`() {
        val open = IntroTimings(intro = SkipSpan(2_000_000, null))

        assertEquals(emptyList<SkipWindow>(), mergedSkipWindows(emptyList(), open, durationMs = null))
        assertEquals(
            listOf(SkipWindow(SkipKind.Intro, 2_000_000, 3_000_000)),
            mergedSkipWindows(emptyList(), open, durationMs = 3_000_000),
        )
    }

    @Test
    fun `before the length is known a part with an end is kept`() {
        assertEquals(
            listOf(SkipWindow(SkipKind.Intro, 60_000, 140_000)),
            mergedSkipWindows(emptyList(), IntroTimings(intro = database.intro), durationMs = null),
        )
    }
}
