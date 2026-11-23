package codes.afk.velvet.core.playback

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** When the picture under the player's glass is copied: only while glass is shown, steadily only while it plays. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy, runCurrent
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VideoFramesTest {
    private val frames = VideoFrames()
    private val playing = MutableStateFlow(true)
    private var copies = 0
    private var answer: Copy = Copy.Done(ImageBitmap(2, 1))
    private val source = FrameSource {
        copies++
        answer
    }

    private fun TestScope.sampling() = backgroundScope.launch { sampleFrames(frames, source, playing, PER_SECOND) }

    private fun want(on: Boolean) {
        frames.wanted = on
        Snapshot.sendApplyNotifications()
    }

    @Test
    fun nothingIsCopiedWhileNoGlassWantsIt() = runTest {
        sampling()
        advanceTimeBy(SECOND)

        assertEquals(0, copies)
        assertFalse(frames.ready)
    }

    @Test
    fun whilePlayingUnderGlassThePictureIsCopiedAtTheRate() = runTest {
        sampling()
        runCurrent()
        want(true)
        advanceTimeBy(SECOND)

        // At 0 ms and every 83 ms after: 12 within the second, 13 counting the one at 996 ms.
        assertTrue("$copies copies", copies in PER_SECOND..PER_SECOND + 1)
        assertTrue(frames.ready)
    }

    @Test
    fun pausedItIsCopiedOnce() = runTest {
        playing.value = false
        sampling()
        runCurrent()
        want(true)
        advanceTimeBy(SECOND * 3)

        assertEquals(1, copies)
        assertTrue(frames.ready)
    }

    @Test
    fun copyingStopsTheMomentTheGlassGoes() = runTest {
        sampling()
        runCurrent()
        want(true)
        advanceTimeBy(SECOND / 2)
        val before = copies

        want(false)
        advanceTimeBy(SECOND * 2)

        assertEquals(before, copies)
    }

    @Test
    fun beforeTheFirstFrameItKeepsAskingEvenWhilePaused() = runTest {
        playing.value = false
        answer = Copy.NotYet
        sampling()
        runCurrent()
        want(true)
        advanceTimeBy(SECOND / 2)
        assertFalse(frames.ready)
        assertTrue("asked again and again: $copies", copies > 1)

        answer = Copy.Done(ImageBitmap(2, 1))
        advanceTimeBy(SECOND)
        val afterFirst = copies
        advanceTimeBy(SECOND)

        assertTrue(frames.ready)
        assertEquals("then once, as paused", afterFirst, copies)
    }

    @Test
    fun aPictureThatCannotBeCopiedLeavesTheGlassSolidForGood() = runTest {
        answer = Copy.Failed
        sampling()
        runCurrent()
        want(true)
        advanceTimeBy(SECOND)

        assertEquals(1, copies)
        assertFalse(frames.ready)
    }

    private companion object {
        const val PER_SECOND = 12
        const val SECOND = 1_000L
    }
}
