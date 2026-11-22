package codes.afk.velvet.core.testing

import codes.afk.velvet.core.common.Logger
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration
import kotlin.time.toJavaDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** A [Logger] that keeps every line, so tests can assert on what was logged (and that secrets were not). */
public class FakeLogger : Logger {
    private val recorded = mutableListOf<String>()

    /** Every line logged so far as `D/tag: message` or `W/tag: message`. */
    public val lines: List<String>
        get() = recorded.toList()

    override fun debug(tag: String, message: String) {
        recorded += "D/$tag: $message"
    }

    override fun warn(tag: String, message: String) {
        recorded += "W/$tag: $message"
    }
}

/** A clock that stands still until the test moves it, so cache freshness and timestamps are deterministic. */
public class FixedClock(start: Instant = DEFAULT_START) : Clock() {
    @Volatile private var now = start

    override fun instant(): Instant = now

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    /** Moves the clock forward by [duration]. */
    public fun advanceBy(duration: Duration) {
        now = now.plus(duration.toJavaDuration())
    }

    public companion object {
        /** An arbitrary fixed start so tests need not invent one. */
        public val DEFAULT_START: Instant = Instant.parse("2026-11-22T10:00:00Z")
    }
}

/**
 * Makes `Dispatchers.Main` a test dispatcher for the duration of a test, so a ViewModel's `viewModelScope` can be
 * driven with the test's scheduler. Pass the test's own dispatcher to share its virtual time.
 */
@OptIn(ExperimentalCoroutinesApi::class) // Dispatchers.setMain and resetMain
public class MainDispatcherRule(public val dispatcher: TestDispatcher = StandardTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
