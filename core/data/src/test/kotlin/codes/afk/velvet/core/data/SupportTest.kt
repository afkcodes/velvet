package codes.afk.velvet.core.data

import android.database.sqlite.SQLiteException
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class) // virtual-time inspection: currentTime
class SupportTest {
    @Test
    fun `mapParallel runs everything at once up to the limit, and keeps the input order`() = runTest {
        val results =
            List(MAX_CONCURRENT_REQUESTS) { it }
                .mapParallel { index ->
                    delay(100)
                    index * 2
                }

        assertEquals(List(MAX_CONCURRENT_REQUESTS) { it * 2 }, results)
        assertEquals(100, currentTime)
    }

    @Test
    fun `mapParallel never runs more than the limit at once`() = runTest {
        List(MAX_CONCURRENT_REQUESTS + 1) { it }.mapParallel { delay(100) }

        assertEquals(200, currentTime)
    }

    @Test
    fun `storage turns io and sqlite failures into a storage error`() {
        assertEquals(Outcome.Success(3), storage { 3 })
        assertEquals(Outcome.Failure(DomainError.Storage), storage { throw IOException("disk full") })
        assertEquals(Outcome.Failure(DomainError.Storage), storage { throw SQLiteException("no such table") })
    }

    @Test
    fun `storage does not swallow cancellation or bugs`() {
        assertThrows(CancellationException::class.java) { storage { throw CancellationException("cancelled") } }
        assertThrows(IllegalStateException::class.java) { storage { error("a bug") } }
    }
}
