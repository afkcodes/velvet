package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The player's reads through the storage buffer: what comes from where. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class StorageReadsTest {
    private val network = FakeNetwork(FIRST_LINK, FRESH_LINK)
    private val cursor = ReadCursor()
    private val plan = TEST_PLAN

    private suspend fun TestScope.reads(plan: ReadAheadPlan = this@StorageReadsTest.plan): StorageReads {
        val storage = testStorage(budget = 1_000_000, io = StandardTestDispatcher(testScheduler))
        storage.cache()
        return StorageReads(network, storage, cursor, plan)
    }

    @Test
    fun `a new file is asked for once to learn its length, then read a piece at a time`() = runTest {
        val source = reads().createDataSource()

        assertEquals(testFile.size.toLong(), source.open(fileSpec()))
        assertArrayEquals(testFile, source.readToEnd())
        source.close()

        val pieces = (2L until 16L).map { it * TEST_PIECE to TEST_PIECE }
        assertEquals(listOf(0L to C.LENGTH_UNSET.toLong()) + pieces, network.requests())
        assertEquals(Claim(TEST_KEY, 15 * TEST_PIECE, 16 * TEST_PIECE, 16 * TEST_PIECE, TEST_PIECE), cursor.claim.value)
    }

    @Test
    fun `the file's size is known once its link is open, for that file alone`() = runTest {
        val source = reads().createDataSource()
        assertNull(cursor.fileBytes(TEST_KEY))

        source.open(fileSpec())

        assertEquals(testFile.size.toLong(), cursor.fileBytes(TEST_KEY))
        assertNull(cursor.fileBytes("velvet.another"))
        assertNull(cursor.fileBytes(null))
        source.close()
    }

    @Test
    fun `a first read stays one request until the piece size is known, then is cut again at that size's next piece`() =
        runTest {
            val source = reads(ReadAheadPlan(minPieceBytes = TEST_PIECE, maxPieceBytes = 4 * TEST_PIECE))
            val first = source.createDataSource()
            first.open(fileSpec())
            first.read(ByteArray(TEST_PIECE.toInt()), 0, QUARTER)
            assertEquals(Claim.OPEN_ENDED, cursor.claim.value?.end)

            cursor.size(TEST_KEY, TEST_PIECE)
            first.read(ByteArray(TEST_PIECE.toInt()), 0, QUARTER)

            // The open-ended request is closed where it read, so it never holds what comes after its claim.
            assertEquals(Claim(TEST_KEY, QUARTER.toLong(), TEST_PIECE, 16 * TEST_PIECE, TEST_PIECE), cursor.claim.value)
            first.readToEnd()
            first.close()
            val pieces = (1L until 16L).map { it * TEST_PIECE to TEST_PIECE }
            val cutAgain = QUARTER.toLong() to TEST_PIECE - QUARTER
            assertEquals(listOf(0L to C.LENGTH_UNSET.toLong(), cutAgain) + pieces, network.requests())
        }

    @Test
    fun `a piece cut larger before the size was known is cut again at once when it is`() = runTest {
        val source = reads(ReadAheadPlan(minPieceBytes = TEST_PIECE, maxPieceBytes = 4 * TEST_PIECE))
        source.createDataSource().apply {
            open(fileSpec())
            read(ByteArray(TEST_PIECE.toInt()), 0, QUARTER)
            close()
        }
        network.requests()
        val start = source.createDataSource()
        start.open(fileSpec().subrange(48))
        start.read(ByteArray(TEST_PIECE.toInt()), 0, QUARTER)
        assertEquals(Claim(TEST_KEY, 48, 4 * TEST_PIECE, 16 * TEST_PIECE, 4 * TEST_PIECE), cursor.claim.value)

        cursor.size(TEST_KEY, TEST_PIECE)
        start.read(ByteArray(TEST_PIECE.toInt()), 0, QUARTER)
        start.close()

        // Up to the first quarter came from storage; the rest of the piece is asked for at the new size, from there.
        assertEquals(Claim(TEST_KEY, QUARTER.toLong(), TEST_PIECE, 16 * TEST_PIECE, TEST_PIECE), cursor.claim.value)
        assertEquals(listOf(QUARTER.toLong() to TEST_PIECE - QUARTER), network.requests())
    }

    @Test
    fun `Media3 reads a stretch another request holds open from the network, and stores none of it`() = runTest {
        val storage = testStorage(budget = 1_000_000, io = StandardTestDispatcher(testScheduler))
        val cache = checkNotNull(storage.cache())
        val writer = PieceWriter(cache, network, FIRST_LINK.toUri(), TEST_KEY, StandardTestDispatcher(testScheduler))
        val player = CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory(network).createDataSource()

        // A request open to the end holds everything after where it reads: the piece after it is downloaded, not kept.
        player.open(fileSpec().subrange(4 * TEST_PIECE))
        player.read(ByteArray(QUARTER), 0, QUARTER)
        assertEquals(PieceResult.Written, writer.write(Piece(5 * TEST_PIECE, 6 * TEST_PIECE)))
        assertEquals(0L, cache.held(5 * TEST_PIECE, TEST_PIECE))
        player.close()

        // One bounded to its piece holds only that piece.
        player.open(fileSpec().subrange(8 * TEST_PIECE, TEST_PIECE))
        player.read(ByteArray(QUARTER), 0, QUARTER)
        assertEquals(PieceResult.Written, writer.write(Piece(9 * TEST_PIECE, 10 * TEST_PIECE)))
        assertEquals(TEST_PIECE, cache.held(9 * TEST_PIECE, TEST_PIECE))
        player.close()
    }

    @Test
    fun `with no size known, the first read turns into pieces of the largest size a piece on`() = runTest {
        val source = reads(ReadAheadPlan(minPieceBytes = TEST_PIECE, maxPieceBytes = 4 * TEST_PIECE))
        source.createDataSource().apply {
            open(fileSpec())
            readToEnd()
            close()
        }

        val pieces = listOf(8L, 12L).map { it * TEST_PIECE to 4 * TEST_PIECE }
        assertEquals(listOf(0L to C.LENGTH_UNSET.toLong()) + pieces, network.requests())
    }

    private companion object {
        /** A read: the fake network sends a quarter of a piece at a time. */
        const val QUARTER = (TEST_PIECE / 4).toInt()
    }

    @Test
    fun `a recovered link to the same release reads what was stored, with no network read`() = runTest {
        val reads = reads()
        reads.createDataSource().apply {
            open(fileSpec(FIRST_LINK))
            readToEnd()
            close()
        }
        network.requests()

        val fresh = reads.createDataSource()
        assertEquals(testFile.size.toLong(), fresh.open(fileSpec(FRESH_LINK)))
        assertArrayEquals(testFile, fresh.readToEnd())
        fresh.close()

        assertEquals(emptyList<Pair<Long, Long>>(), network.requests())
    }

    @Test
    fun `a seek into what is stored reads it back from storage`() = runTest {
        val reads = reads()
        reads.createDataSource().apply {
            open(fileSpec())
            readToEnd()
            close()
        }
        network.requests()

        val seek = reads.createDataSource()
        seek.open(fileSpec().subrange(5 * TEST_PIECE + 7))
        assertArrayEquals(testFile.copyOfRange((5 * TEST_PIECE + 7).toInt(), testFile.size), seek.readToEnd())

        assertEquals(emptyList<Pair<Long, Long>>(), network.requests())
    }

    @Test
    fun `the download meter counts what came over the network, never what came back from storage`() = runTest {
        val reads = reads()
        repeat(2) {
            reads.createDataSource().apply {
                open(fileSpec())
                readToEnd()
                close()
            }
        }

        assertEquals(testFile.size.toLong(), network.meter.downloadedBytes)
    }

    @Test
    fun `a cache that fails is passed by, and the player's retry reads from the network`() = runTest {
        val reads = reads()
        val folder = File(RuntimeEnvironment.getApplication().cacheDir, "media")
        folder.setWritable(false)
        try {
            val source = reads.createDataSource()
            assertThrows(IOException::class.java) { source.open(fileSpec()) }
            source.close()

            assertEquals(testFile.size.toLong(), source.open(fileSpec()))
            assertArrayEquals(testFile, source.readToEnd())
            source.close()
        } finally {
            folder.setWritable(true)
        }
    }

    @Test
    fun `requests that are not a stored file's go straight to the network`() = runTest {
        val source = reads().createDataSource()
        val subtitle = DataSpec(Uri.parse(FIRST_LINK))

        assertEquals(testFile.size.toLong(), source.open(subtitle))
        assertArrayEquals(testFile, source.readToEnd())
        source.close()

        assertEquals(listOf(0L to C.LENGTH_UNSET.toLong()), network.requests())
        assertEquals(null, cursor.claim.value)
    }

    @Test
    fun `without a storage buffer everything comes from the network`() {
        val source = StorageReads(network, storage = null, cursor = cursor, plan = plan).createDataSource()

        source.open(fileSpec())
        assertArrayEquals(testFile, source.readToEnd())
        source.close()

        assertEquals(listOf(0L to C.LENGTH_UNSET.toLong()), network.requests())
        assertTrue(cursor.claim.value == null)
    }
}
