package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ConnectionSpeed
import codes.afk.velvet.core.model.Transport
import codes.afk.velvet.core.testing.FakeConnectionSpeedStore
import codes.afk.velvet.core.testing.FakeNetworkMonitor
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The usual sustained speed per kind of network, learned from the player's samples. */
class ConnectionSpeedRepositoryTest {
    private val store = FakeConnectionSpeedStore()
    private val network = FakeNetworkMonitor(initialKind = Transport.Wifi)
    private val speeds = DefaultConnectionSpeedRepository(store, network)

    @Test
    fun `the speed is unknown until it is first measured`() = runTest {
        assertNull(speeds.current.first())

        speeds.record(25_000_000)

        assertEquals(ConnectionSpeed(Transport.Wifi, 25_000_000), speeds.current.first())
    }

    @Test
    fun `each sample moves the usual speed a fifth of the way towards it`() = runTest {
        speeds.record(25_000_000)
        speeds.record(15_000_000)
        assertEquals(23_000_000L, speeds.current.first()?.bitsPerSecond)

        speeds.record(43_000_000)
        assertEquals(27_000_000L, speeds.current.first()?.bitsPerSecond)
    }

    @Test
    fun `each kind of network keeps its own speed, and the current one is the network's in use`() = runTest {
        speeds.record(25_000_000)
        network.kind.value = Transport.Cellular
        assertNull(speeds.current.first())

        speeds.record(8_000_000)
        assertEquals(ConnectionSpeed(Transport.Cellular, 8_000_000), speeds.current.first())

        network.kind.value = Transport.Wifi
        assertEquals(ConnectionSpeed(Transport.Wifi, 25_000_000), speeds.current.first())
    }

    @Test
    fun `with no network nothing is known and nothing is learned`() = runTest {
        speeds.record(25_000_000)
        network.kind.value = null

        assertNull(speeds.current.first())
        assertEquals(Outcome.Success(Unit), speeds.record(1_000_000))
        assertEquals(mapOf(Transport.Wifi to 25_000_000L), store.speeds.first())
    }

    @Test
    fun `a sample of nothing is not learned`() = runTest {
        speeds.record(0)

        assertNull(speeds.current.first())
    }

    @Test
    fun `a sample that can't be written is a storage failure`() = runTest {
        store.failWith = IOException("disk full")

        assertEquals(Outcome.Failure(DomainError.Storage), speeds.record(25_000_000))
    }

    @Test
    fun `the moving average starts at the first sample`() {
        assertEquals(30_000_000L, movingAverage(null, 30_000_000))
        assertEquals(28_000_000L, movingAverage(30_000_000, 20_000_000))
    }
}
