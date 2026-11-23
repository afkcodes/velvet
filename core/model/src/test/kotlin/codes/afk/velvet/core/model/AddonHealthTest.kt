package codes.afk.velvet.core.model

import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddonHealthTest {
    private val now = Instant.parse("2026-11-23T12:00:00Z")

    private fun call(daysAgo: Double, answered: Boolean = true, millis: Long = 400) =
        AddonCall(now.minusSeconds((daysAgo * 86_400).toLong()), answered, millis.milliseconds)

    @Test
    fun `an add-on that was never asked is unknown`() {
        assertEquals(AddonHealth.Unknown, emptyList<AddonCall>().health(now))
    }

    @Test
    fun `the answered share and the usual time cover the last seven days`() {
        val health =
            listOf(
                    call(1.0, millis = 300),
                    call(2.0, millis = 900),
                    call(3.0, millis = 600),
                    call(4.0, answered = false, millis = 8000),
                    call(10.0, answered = false),
                )
                .health(now)

        assertEquals(75, health.answeredPercent)
        assertEquals(600.milliseconds, health.usualAnswer)
    }

    @Test
    fun `connected follows the latest call, and the last answer is the latest one that was answered`() {
        val health = listOf(call(2.0, millis = 500), call(1.0, millis = 700), call(0.1, answered = false)).health(now)

        assertEquals(false, health.connected)
        assertEquals(700.milliseconds, health.lastAnswerTook)
        assertEquals(now.minusSeconds(86_400), health.lastAnswerAt)
    }

    @Test
    fun `calls older than the window leave no percentage but still say whether it was connected`() {
        val health = listOf(call(9.0, millis = 500)).health(now)

        assertEquals(true, health.connected)
        assertNull(health.answeredPercent)
        assertNull(health.usualAnswer)
    }

    @Test
    fun `an add-on that never answered has no last answer`() {
        val health = listOf(call(1.0, answered = false), call(0.5, answered = false)).health(now)

        assertEquals(false, health.connected)
        assertNull(health.lastAnswerAt)
        assertEquals(0, health.answeredPercent)
        assertNull(health.usualAnswer)
    }
}
