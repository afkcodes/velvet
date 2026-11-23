package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Virtual time throughout: `delay` stands in for an add-on that takes that long to answer. */
@OptIn(ExperimentalCoroutinesApi::class) // virtual-time inspection: currentTime and the scheduler
class FanOutTest {
    private val a = addon("a")
    private val b = addon("b")
    private val c = addon("c")

    /** The virtual time at which each snapshot was emitted. */
    private val emittedAt = mutableListOf<Long>()

    private fun TestScope.run(
        addons: List<Addon>,
        timeout: Duration = 5.seconds,
        maxConcurrent: Int = 8,
        fetch: suspend (Addon) -> Outcome<String>,
    ) = fanOut(addons, timeout, maxConcurrent, fetch = fetch).onEach { emittedAt += currentTime }

    private fun ok(addon: Addon): Outcome<String> = Outcome.Success(addon.manifest.id)

    private fun AddonResponses<String>.answeredIds() = answered.map { it.addon.manifest.id }

    private fun AddonResponses<String>.pendingIds() = pending.map { it.manifest.id }

    @Test
    fun `emits a snapshot as each add-on answers, in the order they answer`() = runTest {
        val delays = mapOf("a" to 100L, "b" to 300L, "c" to 200L)

        val updates =
            run(listOf(a, b, c)) { addon ->
                    delay(delays.getValue(addon.manifest.id))
                    ok(addon)
                }
                .toList()

        assertEquals(listOf(100L, 200L, 300L), emittedAt)
        assertEquals(listOf(listOf("a"), listOf("a", "c"), listOf("a", "b", "c")), updates.map { it.answeredIds() })
        assertEquals(listOf(listOf("b", "c"), listOf("b"), emptyList()), updates.map { it.pendingIds() })
    }

    @Test
    fun `a slow add-on times out without delaying the others`() = runTest {
        val updates =
            run(listOf(a, b), timeout = 1.seconds) { addon ->
                    delay(if (addon === b) 60.seconds else 100.milliseconds)
                    ok(addon)
                }
                .toList()

        assertEquals(listOf(100L, 1_000L), emittedAt)
        assertEquals(Outcome.Success("a"), updates.first().answered.single().outcome)
        assertEquals(Outcome.Failure(DomainError.Timeout), updates.last().answered.last().outcome)
        assertTrue(updates.last().isComplete)
    }

    @Test
    fun `a failing add-on does not affect the others`() = runTest {
        val last =
            run(listOf(a, b, c)) { addon ->
                    if (addon === b) Outcome.Failure(DomainError.Http(500)) else ok(addon)
                }
                .toList()
                .last()

        assertEquals(
            listOf(Outcome.Success("a"), Outcome.Failure(DomainError.Http(500)), Outcome.Success("c")),
            last.answered.map { it.outcome },
        )
    }

    @Test
    fun `AIOStreams comes first even when it answers last, others keep the user's order`() = runTest {
        val aio = addon("aio", isAiostreams = true)

        val updates =
            run(listOf(a, aio, b)) { addon ->
                    delay(if (addon === aio) 500 else 100)
                    ok(addon)
                }
                .toList()

        assertEquals(listOf(listOf("a"), listOf("a", "b"), listOf("aio", "a", "b")), updates.map { it.answeredIds() })
        assertEquals(listOf(listOf("aio", "b"), listOf("aio"), emptyList()), updates.map { it.pendingIds() })
    }

    @Test
    fun `with no add-ons the flow emits one complete empty snapshot`() = runTest {
        val updates = run(emptyList()) { error("never called") }.toList()

        assertEquals(listOf(AddonResponses<String>(emptyList(), emptyList())), updates)
        assertTrue(updates.single().isComplete)
    }

    @Test
    fun `never runs more requests at once than the limit`() = runTest {
        var running = 0
        var peak = 0

        val last =
            run(listOf(a, b, c, addon("d"), addon("e")), maxConcurrent = 2) { addon ->
                    running++
                    peak = maxOf(peak, running)
                    delay(100)
                    running--
                    ok(addon)
                }
                .toList()
                .last()

        assertEquals(2, peak)
        assertEquals(300L, currentTime)
        assertEquals(5, last.answered.size)
    }

    @Test
    fun `the timeout starts when the request starts, not while it waits for a slot`() = runTest {
        val last =
            run(listOf(a, b), timeout = 1.seconds, maxConcurrent = 1) { addon ->
                    delay(800)
                    ok(addon)
                }
                .toList()
                .last()

        assertEquals(listOf(Outcome.Success("a"), Outcome.Success("b")), last.answered.map { it.outcome })
        assertEquals(1_600L, currentTime)
    }

    @Test
    fun `stopping the collector cancels requests still in flight`() = runTest {
        var cancelled = false

        val first =
            run(listOf(a, b)) { addon ->
                    if (addon === a) {
                        ok(addon)
                    } else {
                        try {
                            awaitCancellation()
                        } catch (e: CancellationException) {
                            cancelled = true
                            throw e
                        }
                    }
                }
                .first()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("a"), first.answeredIds())
        assertTrue(cancelled)
    }
}
