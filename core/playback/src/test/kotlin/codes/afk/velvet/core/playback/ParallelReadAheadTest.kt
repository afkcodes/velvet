package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.ContentMetadataMutations
import codes.afk.velvet.core.model.HostConnections
import codes.afk.velvet.core.model.ParallelDownloading
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The read-ahead over several connections (parallel downloading). Most tests run over [GatedServer], their downloads on
 * their own threads, the test deciding how many reads come each second on the probe's clock ([elapsedMs]). The file is
 * 16 pieces of 1 KiB; 16 KiB over 16 minutes is 17 bytes a second, so 20 minutes ahead is the whole file.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ParallelReadAheadTest {
    private val length = testFile.size.toLong()
    private val parts = EngineParts()
    private val player = MutableStateFlow(PlayerState(status = PlaybackStatus.Playing, durationMs = 16L * 60 * 1_000))
    private val memory = FakeParallelDownloadsMemory()
    private val parallel = parallelDownloads(memory)
    private val logger = WatchedLogger()
    private val server = GatedServer()
    private val elapsedMs = AtomicLong()
    private var readAhead: ReadAhead? = null

    /** A test over the gated server: once it ends, the read-ahead closes and the gate opens, so every download ends. */
    private fun gated(body: suspend TestScope.() -> Unit) = runTest {
        try {
            body()
        } finally {
            readAhead?.close()
            server.free()
        }
    }

    private fun holds(piece: Long) = Claim(TEST_KEY, piece * TEST_PIECE, (piece + 1) * TEST_PIECE, length, TEST_PIECE)

    private fun pieces(vararg numbers: Long) = numbers.map { it * TEST_PIECE }

    private fun remembers(connections: Int) {
        memory.hosts.value = mapOf(TEST_HOST to HostConnections(connections, TEST_NOW))
    }

    /** Follows the file over the gated server, its bookkeeping and downloads on the IO dispatcher. */
    private suspend fun TestScope.follow(
        storage: MediaStorage = testStorage(1_000_000, Dispatchers.IO),
        link: String = FIRST_LINK,
    ): Cache {
        val cache = checkNotNull(storage.cache())
        readAhead =
            ReadAhead(storage, server, parts, parallel, logger, TEST_PLAN, TRIAL_MS) { elapsedMs.get() }
                .apply {
                    open()
                    follow(backgroundScope, TEST_KEY, link, player)
                }
        return cache
    }

    /** A second on the probe's clock in which [reads] reads come in all; then [connections] wait for more. */
    private fun second(reads: Int, connections: Int) {
        elapsedMs.addAndGet(1_000)
        server.pass(reads)
        server.settle(connections)
    }

    /** Lets every waiting connection read once, again and again, until [count] new ones have opened; where. */
    private fun untilOpened(count: Int, waiting: Int): List<Long> {
        val made = mutableListOf<Long>()
        repeat(MAX_ROUNDS) {
            if (made.size >= count) return made
            server.pass(waiting)
            server.settle(waiting)
            made += server.opened()
        }
        return made
    }

    private suspend fun learned(): HostConnections? =
        withContext(Dispatchers.IO) { withTimeout(WAIT_MS) { memory.hosts.first { TEST_HOST in it } }[TEST_HOST] }

    private suspend fun logged(words: String) =
        withContext(Dispatchers.IO) {
            withTimeout(WAIT_MS) { logger.lines.first { lines -> lines.any { words in it } } }
        }

    @Test
    fun `four connections fetch four pieces at once, each its own, none the player's`() = gated {
        remembers(4)
        follow()

        parts.cursor.claim(holds(0))
        server.settle(4)

        assertEquals(pieces(1, 2, 3, 4), server.opened().sorted())
        assertEquals(4, parts.readAhead.connections)
        assertTrue(parts.readAhead.downloading.value)

        // Four pieces' worth of reads among them: every byte counts once, and no piece is asked twice.
        server.pass(4 * READS_A_PIECE)
        server.settle(4)

        assertEquals(4 * TEST_PIECE, server.meter.downloadedBytes)
        val asked = server.opened()
        assertEquals(asked.distinct(), asked)
        assertTrue(asked.none { it in pieces(0, 1, 2, 3, 4) })
    }

    @Test
    fun `a seek gives up the pieces it leaves out and takes those after the player's new place`() = gated {
        remembers(4)
        follow()
        parts.cursor.claim(holds(0))
        server.settle(4)
        server.opened()

        parts.cursor.claim(holds(10))

        assertEquals(pieces(11, 12, 13, 14), untilOpened(count = 4, waiting = 4).sorted())
    }

    @Test
    fun `a piece in flight is kept through a re-buffer, and the next is taken after it`() = gated {
        memory.choice.value = ParallelDownloading.Off
        follow()
        parts.cursor.claim(holds(0))
        server.settle(1)
        server.opened()

        player.value = player.value.copy(status = PlaybackStatus.Buffering(0))
        server.pass(READS_A_PIECE)
        server.settle(1)

        assertEquals(pieces(2), server.opened())
        assertEquals(TEST_PIECE, server.meter.downloadedBytes)
    }

    @Test
    fun `a piece the player reaches is given up, and the one after it taken`() = gated {
        memory.choice.value = ParallelDownloading.Off
        follow()
        parts.cursor.claim(holds(0))
        server.settle(1)
        server.opened()

        parts.cursor.claim(holds(1))

        assertEquals(pieces(2), untilOpened(count = 1, waiting = 1))
    }

    @Test
    fun `the player reaching a piece in flight reads what came of it from storage, not all of it again`() = gated {
        memory.choice.value = ParallelDownloading.Off
        val storage = testStorage(1_000_000, Dispatchers.IO)
        val cache = checkNotNull(storage.cache())
        cache.applyContentMetadataMutations(
            TEST_KEY,
            ContentMetadataMutations().also { ContentMetadataMutations.setContentLength(it, length) },
        )
        follow(storage)
        parts.cursor.claim(holds(0))
        server.settle(1)
        server.pass(READS_A_PIECE / 2)
        server.settle(1)
        server.opened()

        val reads = StorageReads(server, storage, parts.cursor, TEST_PLAN).createDataSource()
        var fromStorage = 0
        val reaching = thread {
            reads.open(fileSpec().subrange(TEST_PIECE))
            fromStorage = reads.read(ByteArray(TEST_PIECE.toInt()), 0, TEST_PIECE.toInt())
            reads.close()
        }
        // The read-ahead's connection reads until it sees its piece given up; then it takes the next.
        val next = untilOpened(count = 1, waiting = 1)
        reaching.join(WAIT_MS)

        assertFalse(reaching.isAlive)
        assertEquals(pieces(2), next)
        assertTrue(fromStorage >= READS_A_PIECE / 2 * READ_BYTES)
        assertEquals(emptyList<Long>(), server.opened())
    }

    @Test
    fun `what the connections bring and what is held stays within the budget`() = gated {
        // A budget of 8 pieces: the file may hold 7, and 4 are already held further on, so 3 more can come at once.
        val storage = testStorage(8 * TEST_PIECE, Dispatchers.IO)
        val cache = checkNotNull(storage.cache())
        PieceWriter(cache, FakeNetwork(FIRST_LINK), FIRST_LINK.toUri(), TEST_KEY, Dispatchers.IO)
            .write(Piece(8 * TEST_PIECE, 12 * TEST_PIECE))
        remembers(4)
        follow(storage)

        parts.cursor.claim(holds(0))
        server.settle(3)

        assertEquals(pieces(1, 2, 3), server.opened().sorted())
        assertEquals(3, parts.readAhead.connections)

        server.pass(3 * READS_A_PIECE)
        server.settle(0)
        withContext(Dispatchers.IO) { withTimeout(WAIT_MS) { parts.readAhead.downloading.first { !it } } }

        assertEquals(7 * TEST_PIECE, cache.held())
        assertEquals(emptyList<Long>(), server.opened())
    }

    @Test
    fun `with parallel downloading off it is one connection, whatever the host served best`() = gated {
        memory.choice.value = ParallelDownloading.Off
        remembers(4)
        follow()

        parts.cursor.claim(holds(0))
        server.settle(1)
        repeat(2 * TRIAL_SECONDS) { second(reads = 1, connections = 1) }

        assertEquals(pieces(1), server.opened())
        assertEquals(1, parts.readAhead.connections)
    }

    @Test
    fun `where a server caps each connection, the probe goes from one to four and keeps four for the host`() = gated {
        follow()
        parts.cursor.claim(holds(0))
        server.settle(1)

        for ((connections, next) in listOf(1 to 2, 2 to 4, 4 to 4)) {
            repeat(TRIAL_SECONDS - 1) { second(reads = connections, connections = connections) }
            second(reads = connections, connections = next)
        }

        assertEquals(HostConnections(4, TEST_NOW), learned())
        assertEquals(4, parts.readAhead.connections)
        assertEquals(4, parallel.connectionsFor(TEST_HOST))
    }

    @Test
    fun `where the line is the limit, more connections don't help and the probe keeps one`() = gated {
        follow()
        parts.cursor.claim(holds(0))
        server.settle(1)

        for ((connections, next) in listOf(1 to 2, 2 to 4, 4 to 4)) {
            repeat(TRIAL_SECONDS - 1) { second(reads = 1, connections = connections) }
            second(reads = 1, connections = next)
        }

        assertEquals(HostConnections(1, TEST_NOW), learned())
        assertEquals(1, parallel.connectionsFor(TEST_HOST))
    }

    @Test
    fun `a server answering 503 to a second connection gets one for the rest of the run, and nothing is learned`() =
        gated {
            dropsToOne(503)
        }

    @Test
    fun `a server answering 429 to a second connection gets one for the rest of the run`() = gated { dropsToOne(429) }

    @Test fun `a link refused to a second connection only drops to one, the first goes on`() = gated { dropsToOne(403) }

    private suspend fun TestScope.dropsToOne(status: Int) {
        server.refuseExtra = status
        follow()
        parts.cursor.claim(holds(0))
        server.settle(1)
        server.opened()
        repeat(TRIAL_SECONDS) { second(reads = 1, connections = 1) }

        logged("one connection from now on")

        assertEquals(1, parallel.connectionsFor(TEST_HOST))
        assertNull(memory.hosts.value[TEST_HOST])
        // The first connection goes on alone, and no line names the link, only its host.
        second(reads = 1, connections = 1)
        assertEquals(pieces(2, 2), server.opened())
        assertFalse(logger.lines.value.any { "token" in it })
    }

    @Test
    fun `a link refused with no other connection open stops them all`() = runTest {
        remembers(4)
        val network = FakeNetwork()
        val storage = testStorage(1_000_000, StandardTestDispatcher(testScheduler))
        storage.cache()
        ReadAhead(storage, network, parts, parallel, logger, TEST_PLAN).apply {
            open()
            follow(backgroundScope, TEST_KEY, FIRST_LINK, player)
        }
        parts.cursor.claim(holds(0))
        runCurrent()
        advanceTimeBy(60_000)
        runCurrent()

        val asked = network.requests().map { it.first }
        assertTrue(asked.isNotEmpty() && asked.all { it in pieces(1, 2, 3, 4) })

        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(emptyList<Pair<Long, Long>>(), network.requests())
    }

    @Test
    fun `a tailnet host is logged as tailnet, never by its name`() = gated {
        server.refuseExtra = 503
        follow(link = "https://box.fake-tailnet.ts.net/d/film.mkv?token=fake")
        parts.cursor.claim(holds(0))
        server.settle(1)
        repeat(TRIAL_SECONDS) { second(reads = 1, connections = 1) }

        logged("one connection from now on")

        assertTrue(logger.lines.value.any { "tailnet answered busy; one connection from now on" in it })
        assertFalse(logger.lines.value.any { "ts.net" in it || "fake-tailnet" in it || "token" in it })
    }

    @Test
    fun `the download meter counts what every connection brings from the network, never what was held`() = runTest {
        // 80 minutes: 20 minutes ahead is 3,600 bytes, pieces 1 to 3; piece 2 is already held.
        player.value = player.value.copy(durationMs = 80L * 60 * 1_000)
        remembers(4)
        val network = FakeNetwork(FIRST_LINK)
        val storage = testStorage(1_000_000, StandardTestDispatcher(testScheduler))
        val cache = checkNotNull(storage.cache())
        PieceWriter(cache, FakeNetwork(FIRST_LINK), FIRST_LINK.toUri(), TEST_KEY, StandardTestDispatcher(testScheduler))
            .write(Piece(2 * TEST_PIECE, 3 * TEST_PIECE))
        ReadAhead(storage, network, parts, parallel, logger, TEST_PLAN).apply {
            open()
            follow(backgroundScope, TEST_KEY, FIRST_LINK, player)
        }

        parts.cursor.claim(holds(0))
        runCurrent()

        assertEquals(listOf(1L, 3L).map { it * TEST_PIECE to TEST_PIECE }, network.requests().sortedBy { it.first })
        assertEquals(2 * TEST_PIECE, network.meter.downloadedBytes)
        assertEquals(3 * TEST_PIECE, cache.held(TEST_PIECE, 3 * TEST_PIECE))
    }

    private companion object {
        const val TRIAL_MS = 3_000L
        const val TRIAL_SECONDS = 3
        const val READS_A_PIECE = 16
        const val READ_BYTES = 64
        const val MAX_ROUNDS = 50
        const val WAIT_MS = 20_000L
    }
}
