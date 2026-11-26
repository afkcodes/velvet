package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.test.utils.FakeDataSet
import androidx.media3.test.utils.FakeDataSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.flowOf
import org.robolectric.RuntimeEnvironment

/** Small pieces, so a test file is a few kilobytes. */
internal const val TEST_PIECE = 1_024L

/** Pieces of [TEST_PIECE] whatever the media's rate. */
internal val TEST_PLAN = ReadAheadPlan(minPieceBytes = TEST_PIECE, maxPieceBytes = TEST_PIECE)

/** A made-up file of 16 pieces, every byte telling its place. */
internal val testFile = ByteArray((16 * TEST_PIECE).toInt()) { it.toByte() }

internal const val FIRST_LINK = "https://dl.debrid.example/d/first/film.mkv?token=one"
internal const val FRESH_LINK = "https://cdn2.debrid.example/d/fresh/film.mkv?token=two"
internal const val TEST_KEY = "velvet.release.test"

/**
 * The file served over a pretend network at [links], a quarter of a piece per read: every request is recorded, and
 * [meter] counts what it sends, as the download meter does on the real HTTP source. [onRead] runs after each read, on
 * the reading thread. A link it doesn't serve is refused with a 404.
 */
@OptIn(UnstableApi::class)
internal class FakeNetwork(vararg links: String, private val onRead: () -> Unit = {}) : DataSource.Factory {
    private val data =
        FakeDataSet().apply {
            links.forEach { link ->
                val file = newData(link)
                testFile.asList().chunked(READ_BYTES).forEach { file.appendReadData(it.toByteArray()) }
            }
        }
    private val sources = mutableListOf<FakeDataSource>()
    private val refused = mutableListOf<DataSpec>()
    val meter = DownloadMeter()

    override fun createDataSource(): DataSource {
        val source =
            if (data.allData.isEmpty()) {
                Refusing()
            } else {
                Serving().also { synchronized(sources) { sources += it } }
            }
        source.addTransferListener(meter)
        return source
    }

    /** The requests made since the last call: where each started and how long it was (-1: to the end). */
    fun requests(): List<Pair<Long, Long>> =
        synchronized(sources) {
                val made = sources.flatMap { it.getAndClearOpenedDataSpecs().toList() } + refused
                refused.clear()
                made
            }
            .map { it.position to it.length }

    private inner class Serving : FakeDataSource(data, /* isNetwork= */ true) {
        override fun onDataRead(bytesRead: Int) = onRead()
    }

    private inner class Refusing : androidx.media3.datasource.BaseDataSource(true) {
        override fun open(dataSpec: DataSpec): Long {
            synchronized(sources) { refused += dataSpec }
            throw HttpDataSource.InvalidResponseCodeException(
                404,
                "Not Found",
                null,
                emptyMap(),
                dataSpec,
                ByteArray(0),
            )
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = C.RESULT_END_OF_INPUT

        override fun getUri(): Uri? = null

        override fun close() = Unit
    }

    private companion object {
        const val READ_BYTES = (TEST_PIECE / 4).toInt()
    }
}

/** A storage buffer in the test's cache directory with [budget] bytes, opened on [io]. */
internal fun testStorage(budget: Long, io: CoroutineDispatcher) =
    MediaStorage(RuntimeEnvironment.getApplication(), { flowOf(budget) }, io, RecordingLogger())

/** A request for the test file at [link], keyed as the player keys it. */
@OptIn(UnstableApi::class)
internal fun fileSpec(link: String = FIRST_LINK): DataSpec =
    DataSpec.Builder().setUri(link).setKey(TEST_KEY).setFlags(DataSpec.FLAG_ALLOW_CACHE_FRAGMENTATION).build()

/** Reads [source] to its end. */
@OptIn(UnstableApi::class)
internal fun DataSource.readToEnd(): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(300)
    while (true) {
        val read = read(buffer, 0, buffer.size)
        if (read == androidx.media3.common.C.RESULT_END_OF_INPUT) return out.toByteArray()
        out.write(buffer, 0, read)
    }
}

/** How much of the test file the cache holds from [start], [length] bytes on. */
@OptIn(UnstableApi::class)
internal fun Cache.held(start: Long = 0, length: Long = testFile.size.toLong()): Long =
    getCachedBytes(TEST_KEY, start, length)
