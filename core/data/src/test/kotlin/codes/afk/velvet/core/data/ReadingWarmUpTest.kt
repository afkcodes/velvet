package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Reading is warmed up once in a process, a moment after Home's first content, on the device the app plays on. */
@OptIn(ExperimentalCoroutinesApi::class) // the test scheduler's clock
class ReadingWarmUpTest {
    private val device = FakePlaybackCapabilities()
    private val warmedOn = mutableListOf<PlaybackCapabilities>()

    @Test
    fun `reading is warmed up a moment after Home's first content, once however often it is asked`() = runTest {
        val warmUp = DefaultReadingWarmUp(device, StandardTestDispatcher(testScheduler)) { warmedOn += it }

        warmUp.afterFirstContent()
        warmUp.afterFirstContent()
        advanceTimeBy(WARM_UP_AFTER_MILLIS - 1)
        runCurrent()
        assertEquals(0, warmedOn.size)

        advanceTimeBy(1)
        runCurrent()
        warmUp.afterFirstContent()
        advanceUntilIdle()
        assertEquals(1, warmedOn.size)
        assertSame(device, warmedOn.single())
    }
}
