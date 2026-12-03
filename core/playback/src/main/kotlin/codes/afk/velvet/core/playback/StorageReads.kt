package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.min
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Where the player reads the media the storage buffer keeps: the stretch it holds ([claim]) and the next byte it reads
 * ([position]), written on the player's loading thread and read by the read-ahead; and the size of the file's pieces
 * ([pieceBytes]), which the read-ahead tells once it knows the media's rate and the player reads by.
 */
internal class ReadCursor {
    private val claims = MutableStateFlow<Claim?>(null)

    private val sized = MutableStateFlow<Pair<String, Long>?>(null)

    val claim: StateFlow<Claim?> = claims.asStateFlow()

    /** The file whose piece size is known, and that size; null until the read-ahead tells it. */
    val sizes: StateFlow<Pair<String, Long>?> = sized.asStateFlow()

    @Volatile
    var position: Long = 0L
        private set

    /** The size of the pieces of the file stored under [key]; null while it isn't known. */
    fun pieceBytes(key: String): Long? = sized.value?.takeIf { it.first == key }?.second

    /** The file stored under [key] is cut into pieces of [pieceBytes] from now on. */
    fun size(key: String, pieceBytes: Long) {
        sized.value = key to pieceBytes
    }

    /** How large the file stored under [key] is, as its server said; null while it isn't known. */
    fun fileBytes(key: String?): Long? = claims.value?.takeIf { it.key == key && it.length != Claim.UNKNOWN }?.length

    private val handover = ReentrantLock()
    private val letGo = handover.newCondition()
    private val writing = mutableSetOf<Piece>()

    /** The read-ahead is writing [piece]. */
    fun writing(piece: Piece) = handover.withLock { writing += piece }

    /** The read-ahead has let go of [piece]: what came of it is in the storage buffer. */
    fun released(piece: Piece) = handover.withLock {
        writing -= piece
        letGo.signalAll()
    }

    /**
     * Waits, [timeoutMs] at most, until the read-ahead writes nothing from [start] to [end]. It gives up a piece the
     * player claims, and stops after the read under way; until it has, Media3's cache keeps the stretch locked, and the
     * player would fetch all of it again over its one connection rather than read from storage what came. Blocks: for
     * the player's loading thread.
     */
    fun awaitReleased(start: Long, end: Long, timeoutMs: Long) {
        handover.withLock {
            var left = TimeUnit.MILLISECONDS.toNanos(timeoutMs)
            try {
                while (left > 0 && writing.any { it.start < end && start < it.end }) left = letGo.awaitNanos(left)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                throw InterruptedIOException()
            }
        }
    }

    fun claim(claim: Claim) {
        position = claim.start
        claims.value = claim
    }

    fun advance(to: Long) {
        position = to
    }

    /** New media: nothing is read yet. */
    fun reset() {
        claims.value = null
    }
}

/**
 * The player's data sources. Media the storage buffer keeps (a request keyed by [StorageKeys]: a file, not an adaptive
 * stream) is read through the cache ([PieceReads] over Media3's [CacheDataSource]); anything else (subtitle files, HLS,
 * DASH) straight from [upstream], as before, and so is everything when the cache can't be opened.
 *
 * A cache that fails while it is read or written is passed by: `FLAG_IGNORE_CACHE_ON_ERROR` makes the player's retry of
 * the failed load read from [upstream] alone. Only [upstream] touches the network, so the download meter on it counts
 * network bytes and never what is read back from storage. The first bytes the player reads of the media, from storage
 * or the network, are when its start's link answered ([start]).
 */
@OptIn(UnstableApi::class)
internal class StorageReads(
    private val upstream: DataSource.Factory,
    private val storage: MediaStorage?,
    private val cursor: ReadCursor,
    private val plan: ReadAheadPlan = ReadAheadPlan(),
    private val start: StartTrace? = null,
) : DataSource.Factory {
    override fun createDataSource(): DataSource = RoutedSource()

    private inner class RoutedSource : DataSource {
        private val listeners = ArrayList<TransferListener>()
        private var direct: DataSource? = null
        private var stored: DataSource? = null
        private var current: DataSource? = null
        private var asked: Uri? = null

        override fun addTransferListener(transferListener: TransferListener) {
            listeners += transferListener
            direct?.addTransferListener(transferListener)
            stored?.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val cache = if (StorageKeys.isStored(dataSpec.key)) storage?.cacheWithin(CACHE_WAIT_MS) else null
            val source = if (cache == null) direct ?: newDirect() else stored ?: newStored(cache)
            current = source
            asked = dataSpec.uri
            return source.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            checkNotNull(current).read(buffer, offset, length).also { if (it > 0) start?.read(asked) }

        override fun getUri(): Uri? = current?.uri

        override fun getResponseHeaders(): Map<String, List<String>> = current?.responseHeaders ?: emptyMap()

        override fun close() {
            val open = current
            current = null
            open?.close()
        }

        private fun newDirect(): DataSource =
            upstream.createDataSource().also { source ->
                listeners.forEach(source::addTransferListener)
                direct = source
            }

        // One cache source for every load of this media, so that one that saw the cache fail goes on without it.
        private fun newStored(cache: Cache): DataSource {
            val cached =
                CacheDataSource.Factory()
                    .setCache(cache)
                    .setUpstreamDataSourceFactory(upstream)
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                    .createDataSource()
            return PieceReads(cached, cache, cursor, plan).also { source ->
                listeners.forEach(source::addTransferListener)
                stored = source
            }
        }
    }

    private companion object {
        /** How long a load waits for the cache to open (it is opened as the player opens, so it rarely waits). */
        const val CACHE_WAIT_MS = 2_000L
    }
}

/**
 * Reads one file's media through the storage buffer a piece at a time ([ReadAheadPlan]), so the player only ever holds
 * the piece it is reading and the read-ahead can fill the ones after it. Pieces are the size [cursor] tells for the
 * file, the largest while it doesn't know it. The first read of a file whose length the cache doesn't know asks for the
 * rest of the file, which tells its length, and turns into pieces at [ReadAheadPlan.firstPieceEnd] if the size is still
 * unknown there. Tells [cursor] what it holds and where it reads.
 *
 * Its open request never reaches past the piece it claims: Media3's cache locks the stretch a request holds open, and
 * reads a locked stretch from the network without storing it, so a read-ahead piece inside it would be downloaded and
 * lost. When the size becomes known and the piece it reads was cut larger (or the first read is still open to the end:
 * a file read at its end first, as an MP4 with its index last or Matroska seeking to its cues, has its first pieces cut
 * before the size is known), it closes the request where it reads and opens it again to that size's next piece; the
 * claim that follows is what lets the read-ahead start after it.
 */
@OptIn(UnstableApi::class)
internal class PieceReads(
    private val cached: DataSource,
    private val cache: Cache,
    private val cursor: ReadCursor,
    private val plan: ReadAheadPlan,
) : DataSource {
    private var spec: DataSpec? = null
    private var key = ""
    private var position = 0L
    private var end = Claim.UNKNOWN
    private var fileLength = Claim.UNKNOWN
    private var pieceEnd = Claim.OPEN_ENDED

    // The size the piece read now was cut by, when that was the file's known size; null when it was cut without it.
    private var cutBy: Long? = null

    // Whether the request open now reads to the end of the file, past the piece it claims (the first read).
    private var openToEnd = false

    override fun addTransferListener(transferListener: TransferListener) = cached.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec
        key = checkNotNull(dataSpec.key)
        position = dataSpec.position
        fileLength = ContentMetadata.getContentLength(cache.getContentMetadata(key))
        if (fileLength == C.LENGTH_UNSET.toLong()) return openWhole(dataSpec)
        end = if (dataSpec.length == C.LENGTH_UNSET.toLong()) fileLength else position + dataSpec.length
        openPiece()
        return end - position
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val ended = end != Claim.UNKNOWN && position >= end
        if (length == 0 || ended) return if (length == 0) 0 else C.RESULT_END_OF_INPUT
        cursor.pieceBytes(key)?.takeIf { it != cutBy && fileLength != Claim.UNKNOWN }?.let(::cutAgain)
        if (position >= pieceEnd) {
            cached.close()
            openPiece()
        }
        val read = cached.read(buffer, offset, min(length.toLong(), pieceEnd - position).toInt())
        if (read != C.RESULT_END_OF_INPUT) {
            position += read
            cursor.advance(position)
        }
        return read
    }

    override fun getUri(): Uri? = cached.uri

    override fun getResponseHeaders(): Map<String, List<String>> = cached.responseHeaders

    override fun close() = cached.close()

    // A file seen for the first time: the rest of it in one request, which tells its length.
    private fun openWhole(dataSpec: DataSpec): Long {
        val length = cached.open(dataSpec)
        val resolved = length != C.LENGTH_UNSET.toLong()
        end = if (resolved) position + length else Claim.UNKNOWN
        fileLength = if (resolved && dataSpec.length == C.LENGTH_UNSET.toLong()) end else Claim.UNKNOWN
        pieceEnd = if (resolved) plan.firstPieceEnd(position) else Claim.OPEN_ENDED
        cutBy = null
        openToEnd = true
        cursor.claim(Claim(key, position, Claim.OPEN_ENDED, fileLength, plan.maxPieceBytes))
        return length
    }

    // The file's size is known now and the piece read was cut otherwise: closes the request where it reads, if it
    // reaches past the new cut, and opens it again to the new size's next piece.
    private fun cutAgain(pieceBytes: Long) {
        val cut = min(plan.pieceEnd(position, pieceBytes), end)
        if (!openToEnd && cut >= pieceEnd) {
            cutBy = pieceBytes
            cursor.claim(Claim(key, position, pieceEnd, fileLength, pieceBytes))
            return
        }
        cached.close()
        openPiece(cut, pieceBytes)
        cutBy = pieceBytes
    }

    private fun openPiece() {
        val known = cursor.pieceBytes(key)
        val pieceBytes = known ?: plan.maxPieceBytes
        openPiece(min(plan.pieceEnd(position, pieceBytes), end), pieceBytes)
        cutBy = known
    }

    // Claims the piece first: the read-ahead gives it up if it was fetching it, and what came is read from storage.
    private fun openPiece(until: Long, pieceBytes: Long) {
        val dataSpec = checkNotNull(spec)
        pieceEnd = until
        openToEnd = false
        cursor.claim(Claim(key, position, pieceEnd, fileLength, pieceBytes))
        cursor.awaitReleased(position, pieceEnd, HANDOVER_MS)
        cached.open(dataSpec.subrange(position - dataSpec.position, pieceEnd - position))
    }

    private companion object {
        /** The longest the player waits for the read-ahead to let go of a piece: it then reads past it. */
        const val HANDOVER_MS = 2_000L
    }
}
