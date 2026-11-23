package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.AddonCall
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.testing.FakeAddonHealthStore
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FixedClock
import java.io.IOException
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy and runCurrent drive the flush
class AddonHealthRecorderTest {
    private val now = Instant.parse("2026-11-23T12:00:00Z")
    private val a = AddonKey("a")
    private val b = AddonKey("b")

    private fun call(secondsAgo: Long, answered: Boolean = true) =
        AddonCall(now.minusSeconds(secondsAgo), answered, 100.milliseconds)

    @Test
    fun `calls that come together are written together, after a short wait`() = runTest {
        val store = FakeAddonHealthStore()
        val recorder = AddonHealthRecorder(store, FixedClock(now), StandardTestDispatcher(testScheduler), FakeLogger())

        recorder.onCall(a, answered = true, elapsed = 400.milliseconds)
        recorder.onCall(b, answered = false, elapsed = 5_000.milliseconds)
        recorder.onCall(a, answered = true, elapsed = 500.milliseconds)
        advanceTimeBy(FLUSH_DELAY - 1.milliseconds)
        runCurrent()
        assertTrue(store.calls.first().isEmpty())

        advanceTimeBy(2.milliseconds)
        runCurrent()

        val written = store.calls.first()
        assertEquals(listOf(true, true), written.getValue(a).map { it.answered })
        assertEquals(listOf(false), written.getValue(b).map { it.answered })
        assertEquals(now, written.getValue(a).first().at)
    }

    @Test
    fun `a store that cannot be written costs a log line, not the recorder`() = runTest {
        val store = FakeAddonHealthStore().apply { failWith = IOException("disk full") }
        val logger = FakeLogger()
        val recorder = AddonHealthRecorder(store, FixedClock(now), StandardTestDispatcher(testScheduler), logger)

        recorder.onCall(a, true, 1.milliseconds)
        advanceTimeBy(FLUSH_DELAY + 1.milliseconds)
        runCurrent()
        store.failWith = null
        recorder.onCall(a, true, 1.milliseconds)
        advanceTimeBy(FLUSH_DELAY + 1.milliseconds)
        runCurrent()

        assertEquals(1, store.calls.first().getValue(a).size)
        assertTrue(logger.lines.single().startsWith("W/AddonHealth"))
    }

    @Test
    fun `calls older than a week are dropped as new ones come in`() {
        val record = mapOf(a to listOf(call(secondsAgo = 8 * 86_400L), call(secondsAgo = 86_400L)))

        val updated = record.withCalls(listOf(a to call(0)), now)

        assertEquals(listOf(86_400L, 0L), updated.getValue(a).map { now.epochSecond - it.at.epochSecond })
    }

    @Test
    fun `an add-on not asked all week keeps its latest call`() {
        val record =
            mapOf(a to listOf(call(secondsAgo = 9 * 86_400L), call(secondsAgo = 8 * 86_400L, answered = false)))

        val updated = record.withCalls(listOf(b to call(0)), now)

        assertEquals(listOf(false), updated.getValue(a).map { it.answered })
        assertEquals(1, updated.getValue(b).size)
    }

    @Test
    fun `only the newest calls are kept`() {
        val many = (1..MAX_CALLS_PER_ADDON + 25).map { call(secondsAgo = it.toLong()) }

        val updated = mapOf(a to many).withCalls(emptyList(), now)

        assertEquals(MAX_CALLS_PER_ADDON, updated.getValue(a).size)
        assertEquals(now.minusSeconds(1), updated.getValue(a).last().at)
    }
}
