package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * When the picture is sampled for its bars and what the area becomes: a round at the first frame, a sample every 10 s
 * of playback until three agree, again after a seek; a new video starts unknown.
 */
@OptIn(UnstableApi::class) // Player.PositionInfo's constructor
@kotlin.OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy, runCurrent
@RunWith(RobolectricTestRunner::class)
class PictureAreaWatchTest {
    private var positionMs = 0L
    private var showsFrame = true
    private var copies = 0
    private var answers: () -> PictureSample = { SCOPE }
    private val source = PictureSource {
        copies++
        answers()
    }

    private fun TestScope.watch(): PictureAreaWatch =
        PictureAreaWatch(backgroundScope, { positionMs }, { showsFrame }, RecordingLogger()).also {
            it.source = source
            it.onNewMedia()
            it.onVideoSizeChanged(VideoSize(1920, 1080))
            runCurrent()
        }

    /** Plays [ms] of the film: the playhead and the clock move together. */
    private fun TestScope.play(ms: Long) {
        repeat((ms / STEP_MS).toInt()) {
            positionMs += STEP_MS
            advanceTimeBy(STEP_MS)
            runCurrent()
        }
    }

    /** Lets [ms] go by with the playhead where it is: paused. */
    private fun TestScope.pause(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    private fun TestScope.settled(): PictureAreaWatch {
        val watch = watch()
        watch.onRenderedFirstFrame()
        runCurrent()
        play(20_000)
        assertEquals(SCOPE_AREA, watch.area.value)
        return watch
    }

    private fun TestScope.seek(watch: PictureAreaWatch, toMs: Long) {
        val from = Player.PositionInfo(null, 0, null, null, 0, positionMs, positionMs, -1, -1)
        positionMs = toMs
        val to = Player.PositionInfo(null, 0, null, null, 0, toMs, toMs, -1, -1)
        watch.onPositionDiscontinuity(from, to, Player.DISCONTINUITY_REASON_SEEK)
        runCurrent()
    }

    @Test
    fun `nothing is copied before the first frame`() = runTest {
        watch()
        play(30_000)

        assertEquals(0, copies)
    }

    @Test
    fun `from the first frame a copy every 10 s of playback, until three agree and the area settles`() = runTest {
        val watch = watch()
        watch.onRenderedFirstFrame()
        runCurrent()
        assertEquals(1, copies)
        assertNull(watch.area.value)

        play(10_000)
        assertEquals(2, copies)
        assertNull(watch.area.value)

        play(10_000)
        assertEquals(3, copies)
        assertEquals(SCOPE_AREA, watch.area.value)

        play(60_000)
        assertEquals("no more once settled", 3, copies)
    }

    @Test
    fun `paused, the frame is copied once, never again as if it agreed with itself`() = runTest {
        val watch = watch()
        watch.onRenderedFirstFrame()
        runCurrent()

        pause(120_000)

        assertEquals(1, copies)
        assertNull(watch.area.value)
    }

    @Test
    fun `only a frame shown where the playhead is gets copied`() = runTest {
        showsFrame = false
        val watch = watch()
        watch.onRenderedFirstFrame()
        play(5_000)
        assertEquals(0, copies)

        showsFrame = true
        play(1_000)

        assertEquals(1, copies)
    }

    @Test
    fun `dark scenes and fades are passed over until pictures agree`() = runTest {
        val sequence = ArrayDeque(listOf(PictureSample.Skipped, PictureSample.Skipped, SCOPE, SCOPE, SCOPE))
        answers = { sequence.removeFirstOrNull() ?: SCOPE }
        val watch = watch()
        watch.onRenderedFirstFrame()
        runCurrent()

        play(30_000)
        assertNull(watch.area.value)
        play(10_000)

        assertEquals(SCOPE_AREA, watch.area.value)
    }

    @Test
    fun `samples that disagree leave the area unknown, and the round ends after two minutes`() = runTest {
        var next = 0
        answers = { if (next++ == 1) WHOLE_FRAME else SCOPE }
        val watch = watch()
        watch.onRenderedFirstFrame()
        runCurrent()

        play(300_000)

        assertNull(watch.area.value)
        assertEquals("a copy at the start and every 10 s for 2 minutes", 13, copies)
    }

    @Test
    fun `a new video forgets the area and waits for its own first frame`() = runTest {
        val watch = settled()
        val before = copies

        watch.onNewMedia()
        runCurrent()
        assertNull(watch.area.value)
        play(30_000)
        assertEquals(before, copies)

        watch.onRenderedFirstFrame()
        runCurrent()
        assertEquals(before + 1, copies)
    }

    @Test
    fun `a seek copies again at once and keeps the area while the samples agree`() = runTest {
        val watch = settled()
        val before = copies

        seek(watch, 3_600_000)

        assertEquals(before + 1, copies)
        assertEquals("no zooming out and back in around a jump", SCOPE_AREA, watch.area.value)
        play(20_000)
        assertEquals(before + 3, copies)
        assertEquals(SCOPE_AREA, watch.area.value)
    }

    @Test
    fun `after a seek, one sample that sees picture inside the bars widens the area at once`() = runTest {
        val watch = settled()
        answers = { WHOLE_FRAME }

        seek(watch, 3_600_000)

        assertEquals(PictureArea.Whole, watch.area.value)
    }

    @Test
    fun `a seek before anything settled starts the round again from where it lands`() = runTest {
        answers = { PictureSample.Skipped }
        val watch = watch()
        watch.onRenderedFirstFrame()
        play(150_000)
        val before = copies

        answers = { SCOPE }
        seek(watch, 3_600_000)
        play(20_000)

        assertEquals(before + 3, copies)
        assertEquals(SCOPE_AREA, watch.area.value)
    }

    @Test
    fun `a picture the platform won't copy leaves the area unknown, even after a seek`() = runTest {
        answers = { PictureSample.Unreadable }
        val watch = watch()
        watch.onRenderedFirstFrame()
        play(60_000)

        seek(watch, 3_600_000)
        play(60_000)

        assertNull(watch.area.value)
        assertEquals(1, copies)
    }

    @Test
    fun `a frame of another shape forgets the area and copies again`() = runTest {
        val watch = settled()
        val before = copies

        watch.onVideoSizeChanged(VideoSize(1440, 1080))
        runCurrent()

        assertNull(watch.area.value)
        assertEquals(before + 1, copies)
    }

    @Test
    fun `a rendition of the same shape keeps the area`() = runTest {
        val watch = settled()
        val before = copies

        watch.onVideoSizeChanged(VideoSize(1280, 720))
        runCurrent()

        assertEquals(SCOPE_AREA, watch.area.value)
        assertEquals(before, copies)
    }

    @Test
    fun `while no surface shows the video nothing is copied, and the round goes on when one does`() = runTest {
        val watch = watch()
        watch.source = null
        watch.onRenderedFirstFrame()
        play(5_000)
        assertEquals(0, copies)

        watch.source = source
        play(1_000)

        assertEquals(1, copies)
    }

    @Test
    fun `released, it copies nothing more`() = runTest {
        val watch = watch()
        watch.onRenderedFirstFrame()
        runCurrent()

        watch.release()
        play(60_000)

        assertEquals(1, copies)
    }

    private companion object {
        const val STEP_MS = 1_000L

        /** A 2.39:1 picture in a 16:9 frame, as the meter measures it in a 108-line copy: 14 lines each side. */
        val SCOPE_BARS = Bars(14f / 108, 14f / 108, 0f, 0f)
        val SCOPE = PictureSample.Counted(SCOPE_BARS, sharp = true)
        val SCOPE_AREA = SCOPE_BARS.area()
        val WHOLE_FRAME = PictureSample.Counted(Bars(0f, 0f, 0f, 0f), sharp = true)
    }
}
