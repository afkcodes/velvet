package codes.afk.velvet.core.common

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TracingTest {
    private val before = Tracing.current
    private val recording = RecordingTracer()

    @Before fun recordSections() = Tracing.install(recording)

    @After fun restore() = Tracing.install(before)

    @Test
    fun `while no trace is recorded a label is never made and the work runs as it is`() = runTest {
        recording.enabled = false

        val sync = traced({ neverMade() }) { 1 }
        val async = tracedAsync({ neverMade() }) { 2 }

        assertEquals(1, sync)
        assertEquals(2, async)
        assertTrue(recording.events.isEmpty())
    }

    @Test
    fun `with nothing installed, sections cost a boolean and go nowhere`() {
        Tracing.install(before)

        assertFalse(Tracing.current.isEnabled)
        assertEquals("done", traced({ neverMade() }) { "done" })
    }

    @Test
    fun `a section opens around its work, nests, and closes when the work throws`() {
        assertThrows(IllegalStateException::class.java) {
            traced("outer") {
                traced({ "inner n=${2 + 1}" }) { recording.events += "work" }
                error("failed")
            }
        }

        assertEquals(listOf("begin outer", "begin inner n=3", "work", "end", "end"), recording.events)
    }

    @Test
    fun `an async section spans suspension and ends with the cookie it began with`() = runTest {
        val value =
            tracedAsync("title.meta") {
                yield()
                42
            }

        assertEquals(42, value)
        val (begin, end) = recording.events
        assertTrue(begin.startsWith("beginAsync title.meta #"))
        assertEquals(begin.replace("beginAsync", "endAsync"), end)
    }

    @Test
    fun `async sections open at once are told apart by their cookies`() {
        tracedAsync("addon.stream") { tracedAsync("addon.stream") {} }

        val cookies = recording.events.map { it.substringAfter('#') }
        assertEquals(listOf(cookies[0], cookies[1], cookies[1], cookies[0]), cookies)
        assertTrue(cookies[0] != cookies[1])
    }

    @Test
    fun `a flow's section ends at the first value it waits for and the values pass untouched`() = runTest {
        val values = flowOf(1, 2, 3).tracedUntil("title.sources") { it >= 2 }.toList()

        assertEquals(listOf(1, 2, 3), values)
        assertEquals(2, recording.events.size)
        assertTrue(recording.events[1].startsWith("endAsync title.sources #"))
    }

    @Test
    fun `a flow that ends before it reaches what is waited for still closes its section`() = runTest {
        flowOf(1).tracedUntil("title.sources") { false }.toList()

        assertEquals(listOf("beginAsync", "endAsync"), recording.events.map { it.substringBefore(' ') })
    }

    private fun neverMade(): String = throw AssertionError("a label was made while no trace is recorded")

    private class RecordingTracer : Tracer {
        var enabled = true
        val events = mutableListOf<String>()

        override val isEnabled: Boolean
            get() = enabled

        override fun beginSection(label: String) {
            events += "begin $label"
        }

        override fun endSection() {
            events += "end"
        }

        override fun beginAsyncSection(label: String, cookie: Int) {
            events += "beginAsync $label #$cookie"
        }

        override fun endAsyncSection(label: String, cookie: Int) {
            events += "endAsync $label #$cookie"
        }
    }
}
