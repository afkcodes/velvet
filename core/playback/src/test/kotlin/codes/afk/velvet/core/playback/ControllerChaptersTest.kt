package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.Label
import androidx.media3.common.Metadata
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.Chapter as ContainerChapter
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import codes.afk.velvet.core.model.PlaybackRequest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

/**
 * The chapters the controller publishes: from the tracks' formats, cleaned up, and gone with the media they belong to.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class ControllerChaptersTest {
    private fun chapter(startMs: Long, title: String? = null, hidden: Boolean = false): ContainerChapter =
        ContainerChapter.Builder()
            .setStartTimeMs(startMs)
            .setHidden(hidden)
            .apply { title?.let { setTitle(Label("eng", it)) } }
            .build()

    private fun withChapters(format: Format, vararg chapters: ContainerChapter): Format =
        format.buildUpon().setMetadata(Metadata(*chapters)).build()

    private fun tracksOf(vararg formats: Format): Tracks =
        Tracks(formats.map { Tracks.Group(TrackGroup(it), false, intArrayOf(1), booleanArrayOf(false)) })

    @Test
    fun `chapters keep their place without a name, one per start, and none at or past the end`() {
        val video = withChapters(TestFormats.video, chapter(0, "Opening"), chapter(300_000), chapter(900_000, "After"))
        // Every track carries the file's chapters; one of them names a chapter the others leave untitled.
        val audio = withChapters(TestFormats.audio("eng"), chapter(300_000, "Part 1"), chapter(-5, "Before"))

        assertEquals(
            listOf(Chapter(0, "Opening"), Chapter(300_000, "Part 1")),
            chaptersOf(tracksOf(video, audio), durationMs = 900_000),
        )
        assertEquals(3, chaptersOf(tracksOf(video, audio), durationMs = null).size)
    }

    @Test
    fun `a name of blanks is no name, and hidden chapters are left out`() {
        val video = withChapters(TestFormats.video, chapter(0, "  "), chapter(60_000, "Secret", hidden = true))

        assertEquals(listOf(Chapter(0, null)), chaptersOf(tracksOf(video), durationMs = null))
    }

    private fun ControllerHarness.untilReady() {
        TestPlayerRunHelper.runUntilPlaybackState(player, Player.STATE_READY)
        repeat(3) {
            TestPlayerRunHelper.runUntilPendingCommandsAreFullyHandled(player)
            ShadowLooper.idleMainLooper()
        }
    }

    private fun TestScope.harness(): ControllerHarness {
        val video = withChapters(TestFormats.video, chapter(0, "Opening"), chapter(40_000), chapter(150_000, "Late"))
        return ControllerHarness(
            backgroundScope,
            tracks = listOf(video, TestFormats.audio("eng")),
            durationMs = 100_000,
        )
    }

    @Test
    fun `the media's chapters are published once its tracks are known, within its length`() = runTest {
        val h = harness()

        h.controller.prepare(PlaybackRequest("https://cdn.example/movie.mkv", "Dune"))
        h.untilReady()

        assertEquals(listOf(Chapter(0, "Opening"), Chapter(40_000)), h.controller.state.value.chapters)
    }

    @Test
    fun `the chapters go as soon as new media is prepared, and the new media's own come with its tracks`() = runTest {
        val h = harness()
        h.controller.prepare(PlaybackRequest("https://cdn.example/movie.mkv", "Dune"))
        h.untilReady()

        h.source.tracks = listOf(TestFormats.video, TestFormats.audio("eng"))
        h.controller.prepare(PlaybackRequest("https://cdn.example/next.mkv", "Dune 2"))

        assertEquals(emptyList<Chapter>(), h.controller.state.value.chapters)
        h.untilReady()
        assertEquals(emptyList<Chapter>(), h.controller.state.value.chapters)
    }
}
