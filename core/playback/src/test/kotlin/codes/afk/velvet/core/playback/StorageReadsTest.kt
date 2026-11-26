package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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
    fun `a first read stays one request until the media's piece size is known, then ends at that size's next piece`() =
        runTest {
            val source = reads(ReadAheadPlan(minPieceBytes = TEST_PIECE, maxPieceBytes = 4 * TEST_PIECE))
            val first = source.createDataSource()
            first.open(fileSpec())
            first.read(ByteArray(TEST_PIECE.toInt()), 0, TEST_PIECE.toInt() / 4)
            assertEquals(Claim.OPEN_ENDED, cursor.claim.value?.end)

            cursor.size(TEST_KEY, TEST_PIECE)
            first.readToEnd()
            first.close()

            val pieces = (1L until 16L).map { it * TEST_PIECE to TEST_PIECE }
            assertEquals(listOf(0L to C.LENGTH_UNSET.toLong()) + pieces, network.requests())
            assertEquals(
                Claim(TEST_KEY, 15 * TEST_PIECE, 16 * TEST_PIECE, 16 * TEST_PIECE, TEST_PIECE),
                cursor.claim.value,
            )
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
