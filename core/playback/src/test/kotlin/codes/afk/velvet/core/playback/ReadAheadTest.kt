package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import codes.afk.velvet.core.model.HostConnections
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The read-ahead over a pretend network, with the player's reads played by hand: where it holds ([Claim]) and whether
 * it is ready. Pieces are 1 KiB and the file 16 of them. It runs in the test's background scope, which `runCurrent`
 * runs and `advanceUntilIdle` would not.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ReadAheadTest {
    private val length = testFile.size.toLong()

    /** 16 KiB over 80 minutes is 3 bytes a second, so 20 minutes ahead is 3,600 bytes. */
    private val eightyMinutes = 80L * 60 * 1_000

    private val parts = EngineParts()
    private val player = MutableStateFlow(PlayerState(status = PlaybackStatus.Playing, durationMs = eightyMinutes))

    private fun holds(piece: Long) = Claim(TEST_KEY, piece * TEST_PIECE, (piece + 1) * TEST_PIECE, length, TEST_PIECE)

    private suspend fun TestScope.follow(
        network: FakeNetwork,
        budget: Long = 1_000_000,
        parallel: ParallelDownloads = oneConnection(),
        plan: ReadAheadPlan = TEST_PLAN,
    ): MediaStorage {
        val storage = testStorage(budget, StandardTestDispatcher(testScheduler))
        storage.cache()
        val readAhead = ReadAhead(storage, network, parts, parallel, RecordingLogger(), plan)
        readAhead.open()
        readAhead.follow(backgroundScope, TEST_KEY, FIRST_LINK, player)
        return storage
    }

    @Test
    fun `it fetches 20 minutes ahead of where the player reads, after its piece, and stops there`() = runTest {
        val network = FakeNetwork(FIRST_LINK)
        val cache = follow(network).cache()!!

        parts.cursor.claim(holds(0))
        runCurrent()

        assertEquals(listOf(1L, 2L, 3L).map { it * TEST_PIECE to TEST_PIECE }, network.requests())
        assertEquals(3 * TEST_PIECE, cache.held(TEST_PIECE, 3 * TEST_PIECE))
        assertEquals(0L, cache.held(4 * TEST_PIECE))
        assertEquals(StorageAhead(3 * TEST_PIECE, 3 * TEST_PIECE * 1_000 / 3), parts.storage.ahead)
    }

    @Test
    fun `it moves on as the player does`() = runTest {
        val network = FakeNetwork(FIRST_LINK)
        follow(network)
        parts.cursor.claim(holds(0))
        runCurrent()
        network.requests()

        parts.cursor.claim(holds(1))
        runCurrent()

        assertEquals(listOf(4 * TEST_PIECE to TEST_PIECE), network.requests())
    }

    @Test
    fun `without the media's rate it keeps three quarters of the budget ahead`() = runTest {
        player.update { it.copy(durationMs = null) }
        val network = FakeNetwork(FIRST_LINK)
        val cache = follow(network, budget = 8 * TEST_PIECE).cache()!!

        parts.cursor.claim(holds(0))
        runCurrent()

        assertEquals(5 * TEST_PIECE, cache.held(TEST_PIECE, 6 * TEST_PIECE))
        assertEquals(0L, cache.held(6 * TEST_PIECE))
    }

    @Test
    fun `it waits while the player first buffers after the start, and goes on once it is ready, paused too`() =
        runTest {
            player.update { it.copy(status = PlaybackStatus.Buffering(40)) }
            val network = FakeNetwork(FIRST_LINK)
            val cache = follow(network).cache()!!
            parts.cursor.claim(holds(0))
            runCurrent()

            assertEquals(emptyList<Pair<Long, Long>>(), network.requests())

            player.update { it.copy(status = PlaybackStatus.Paused) }
            runCurrent()

            assertEquals(3 * TEST_PIECE, cache.held(TEST_PIECE, 3 * TEST_PIECE))
        }

    @Test
    fun `a re-buffer while it plays doesn't stop it, as the next pieces are wanted within seconds`() = runTest {
        val network = FakeNetwork(FIRST_LINK)
        follow(network)
        parts.cursor.claim(holds(0))
        runCurrent()
        network.requests()

        player.update { it.copy(status = PlaybackStatus.Buffering(10)) }
        parts.cursor.claim(holds(1))
        runCurrent()

        assertEquals(listOf(4 * TEST_PIECE to TEST_PIECE), network.requests())
    }

    @Test
    fun `after a seek it waits while the player first buffers there, then goes on`() = runTest {
        val network = FakeNetwork(FIRST_LINK)
        follow(network)
        parts.cursor.claim(holds(0))
        runCurrent()
        network.requests()

        player.update { it.copy(status = PlaybackStatus.Buffering(0)) }
        parts.cursor.claim(holds(8))
        runCurrent()
        assertEquals(emptyList<Pair<Long, Long>>(), network.requests())

        player.update { it.copy(status = PlaybackStatus.Playing) }
        runCurrent()
        assertEquals(listOf(9L, 10L, 11L).map { it * TEST_PIECE to TEST_PIECE }, network.requests())
    }

    @Test
    fun `on a host known to be faster over several connections it doesn't wait for the start's buffering`() = runTest {
        player.update { it.copy(status = PlaybackStatus.Buffering(0)) }
        val memory = FakeParallelDownloadsMemory()
        memory.hosts.value = mapOf(TEST_HOST to HostConnections(4, TEST_NOW))
        val network = FakeNetwork(FIRST_LINK)
        follow(network, parallel = parallelDownloads(memory))

        parts.cursor.claim(holds(0))
        runCurrent()

        assertEquals(listOf(1L, 2L, 3L).map { it * TEST_PIECE }, network.requests().map { it.first }.sorted())
    }

    @Test
    fun `it tells the player to read in pieces of about 4 s of the media once the rate is known`() = runTest {
        // 16 KiB over 80 minutes is 3 bytes a second: 4 s is 12 bytes, so the smallest piece.
        follow(FakeNetwork(FIRST_LINK), plan = ReadAheadPlan(minPieceBytes = 256, maxPieceBytes = 4_096))

        parts.cursor.claim(Claim(TEST_KEY, 0, Claim.OPEN_ENDED, length, 4_096))
        runCurrent()

        assertEquals(256L, parts.cursor.pieceBytes(TEST_KEY))
    }

    @Test
    fun `a file read at its end first is cut to its size once known, and the read-ahead follows at that size`() =
        runTest {
            // As an MP4 with its index last, or Matroska seeking to its cues: the start, the end, then near the start.
            player.update { it.copy(status = PlaybackStatus.Buffering(0), durationMs = null) }
            val network = FakeNetwork(FIRST_LINK)
            val plan = ReadAheadPlan(minPieceBytes = TEST_PIECE, maxPieceBytes = 4 * TEST_PIECE)
            val storage = follow(network, plan = plan)
            val cache = checkNotNull(storage.cache())
            val reads = StorageReads(network, storage, parts.cursor, plan)
            val quarter = (TEST_PIECE / 4).toInt()
            reads.createDataSource().apply {
                open(fileSpec())
                read(ByteArray(quarter), 0, quarter)
                close()
            }
            reads.createDataSource().apply {
                open(fileSpec().subrange(15 * TEST_PIECE))
                readToEnd()
                close()
            }
            val start = reads.createDataSource()
            start.open(fileSpec().subrange(48))
            start.read(ByteArray(quarter), 0, quarter)
            network.requests()

            // 16 KiB over 64 s is 256 bytes a second: 4 s is a 1 KiB piece, smaller than the 4 KiB the player holds.
            player.update { it.copy(status = PlaybackStatus.Playing, durationMs = 64_000) }
            runCurrent()
            assertEquals(emptyList<Pair<Long, Long>>(), network.requests())

            start.read(ByteArray(quarter), 0, quarter)
            runCurrent()

            val requests = network.requests()
            assertEquals(quarter.toLong() to TEST_PIECE - quarter, requests.first())
            assertEquals((1L until 15L).map { it * TEST_PIECE to TEST_PIECE }, requests.drop(1).sortedBy { it.first })
            // Nothing the read-ahead fetched fell in the stretch the player held open: all of it is stored.
            assertEquals(14 * TEST_PIECE, cache.held(TEST_PIECE, 14 * TEST_PIECE))
            start.close()
        }

    @Test
    fun `with the rate unknown it tells the largest pieces, once the player is ready`() = runTest {
        player.update { it.copy(status = PlaybackStatus.Buffering(0), durationMs = null) }
        follow(FakeNetwork(FIRST_LINK), plan = ReadAheadPlan(minPieceBytes = 256, maxPieceBytes = 4_096))
        parts.cursor.claim(Claim(TEST_KEY, 0, Claim.OPEN_ENDED, length, 4_096))
        runCurrent()
        assertNull(parts.cursor.pieceBytes(TEST_KEY))

        player.update { it.copy(status = PlaybackStatus.Playing) }
        runCurrent()

        assertEquals(4_096L, parts.cursor.pieceBytes(TEST_KEY))
    }

    @Test
    fun `it waits until the player reads in pieces`() = runTest {
        val network = FakeNetwork(FIRST_LINK)
        follow(network)

        parts.cursor.claim(Claim(TEST_KEY, 0, Claim.OPEN_ENDED, length, TEST_PIECE))
        runCurrent()

        assertEquals(emptyList<Pair<Long, Long>>(), network.requests())
    }

    @Test
    fun `after a seek it starts again from the new place, keeping what it fetched`() = runTest {
        val network = FakeNetwork(FIRST_LINK)
        val cache = follow(network).cache()!!
        parts.cursor.claim(holds(0))
        runCurrent()
        network.requests()

        parts.cursor.claim(Claim(TEST_KEY, 8 * TEST_PIECE + 100, 9 * TEST_PIECE, length, TEST_PIECE))
        runCurrent()

        assertEquals(listOf(9L, 10L, 11L).map { it * TEST_PIECE to TEST_PIECE }, network.requests())
        assertEquals(3 * TEST_PIECE, cache.held(TEST_PIECE, 3 * TEST_PIECE))
    }

    @Test
    fun `it stops when the title closes, and then frees the storage buffer`() = runTest {
        val network = FakeNetwork(FIRST_LINK)
        val storage = testStorage(1_000_000, StandardTestDispatcher(testScheduler))
        storage.cache()
        val readAhead = ReadAhead(storage, network, parts, oneConnection(), RecordingLogger(), TEST_PLAN)
        readAhead.open()
        readAhead.follow(backgroundScope, TEST_KEY, FIRST_LINK, player)
        assertTrue(storage.state.value.inUse)

        readAhead.close()
        parts.cursor.claim(holds(0))
        runCurrent()

        assertEquals(emptyList<Pair<Long, Long>>(), network.requests())
        assertFalse(storage.state.value.inUse)
    }

    @Test
    fun `a piece in flight stops when the title closes`() = runTest {
        val reading = CountDownLatch(1)
        val goOn = CountDownLatch(1)
        val network =
            FakeNetwork(FIRST_LINK) {
                reading.countDown()
                goOn.await(5, TimeUnit.SECONDS)
            }
        val storage = testStorage(1_000_000, Dispatchers.IO)
        val cache = storage.cache()!!
        val readAhead = ReadAhead(storage, network, parts, oneConnection(), RecordingLogger(), TEST_PLAN)
        readAhead.open()
        readAhead.follow(backgroundScope, TEST_KEY, FIRST_LINK, player)
        parts.cursor.claim(holds(0))
        withContext(Dispatchers.IO) { reading.await(5, TimeUnit.SECONDS) }
        assertTrue(parts.readAhead.downloading.value)

        readAhead.close()
        goOn.countDown()
        withContext(Dispatchers.IO) { storage.state.first { !it.inUse } }

        assertEquals(listOf(TEST_PIECE to TEST_PIECE), network.requests())
        assertTrue(cache.held(TEST_PIECE, TEST_PIECE) < TEST_PIECE)
        assertFalse(parts.readAhead.downloading.value)
    }

    @Test
    fun `its downloads count in the player's download meter, and the network is busy only while it downloads`() =
        runTest {
            val network = FakeNetwork(FIRST_LINK)
            val busy = mutableListOf<Boolean>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                parts.readAhead.downloading.collect { busy += it }
            }
            follow(network)

            parts.cursor.claim(holds(0))
            runCurrent()

            assertEquals(3 * TEST_PIECE, network.meter.downloadedBytes)
            assertEquals(listOf(false, true, false, true, false, true, false), busy)
        }

    @Test
    fun `it keeps the file within the budget by dropping what the player passed longest ago`() = runTest {
        val network = FakeNetwork(FIRST_LINK)
        player.update { it.copy(durationMs = null) }
        val cache = follow(network, budget = 4 * TEST_PIECE).cache()!!
        parts.cursor.claim(holds(0))
        runCurrent()

        parts.cursor.claim(holds(4))
        runCurrent()

        assertEquals(3 * TEST_PIECE, cache.held())
        assertEquals(0L, cache.held(TEST_PIECE, TEST_PIECE))
        assertEquals(TEST_PIECE, cache.held(2 * TEST_PIECE, TEST_PIECE))
        assertEquals(2 * TEST_PIECE, cache.held(5 * TEST_PIECE, 2 * TEST_PIECE))
    }

    @Test
    fun `a dropped connection is tried again a little later`() = runTest {
        var drops = 1
        val network = FakeNetwork(FIRST_LINK) { if (drops-- > 0) throw IOException("connection reset") }
        val cache = follow(network).cache()!!
        parts.cursor.claim(holds(0))
        runCurrent()
        advanceTimeBy(1_999)
        runCurrent()

        assertEquals(0L, cache.held(TEST_PIECE, 3 * TEST_PIECE))

        advanceTimeBy(2)
        runCurrent()

        assertEquals(3 * TEST_PIECE, cache.held(TEST_PIECE, 3 * TEST_PIECE))
    }

    @Test
    fun `a refused link ends it, as the player's recovery brings a new one`() = runTest {
        val network = FakeNetwork()
        follow(network)
        parts.cursor.claim(holds(0))
        runCurrent()
        advanceTimeBy(60_000)
        runCurrent()

        // Media3's writer asks a failing piece once more to its end before it gives up; then nothing more is asked.
        assertEquals(listOf(TEST_PIECE), network.requests().map { it.first }.distinct())
    }
}
