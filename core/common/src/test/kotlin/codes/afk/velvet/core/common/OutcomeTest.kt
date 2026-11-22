package codes.afk.velvet.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class OutcomeTest {
    @Test
    fun `map transforms a success`() {
        val outcome: Outcome<Int> = Outcome.Success(2)
        assertEquals(Outcome.Success("2"), outcome.map { it.toString() })
    }

    @Test
    fun `map keeps a failure without calling the transform`() {
        val outcome: Outcome<Int> = Outcome.Failure(DomainError.Timeout)
        assertEquals(Outcome.Failure(DomainError.Timeout), outcome.map { error("must not run") })
    }
}
