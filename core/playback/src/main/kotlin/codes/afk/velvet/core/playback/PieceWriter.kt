package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext

/** How fetching one piece ended. */
internal enum class PieceResult {
    /** The piece is in the storage buffer. */
    Written,

    /** The player no longer wanted it (it reached it, or a seek left it out); what came is kept. */
    GivenUp,

    /** The network or the cache failed; it may work later. */
    Failed,

    /** The server said it is too busy (429 or 503): it may take fewer connections, or fewer requests, later. */
    Busy,

    /** The link was refused (a 4xx that won't come back): the player's own recovery fetches a new one. */
    Refused,
}

/**
 * Writes pieces of a file into the storage buffer from the network, leaving out what the buffer already holds (Media3's
 * [CacheWriter], blocking, on [io]), each over its own connection, several at once when asked. Its cache source never
 * waits for a stretch the player is writing; a failing cache fails the piece, so nothing is downloaded that goes
 * nowhere. Cancelling the caller stops the download after the read under way, and keeps what came. [received] is told
 * of the bytes each read brings, on the reading thread.
 */
@OptIn(UnstableApi::class)
internal class PieceWriter(
    cache: Cache,
    upstream: DataSource.Factory,
    private val uri: Uri,
    private val key: String,
    private val io: CoroutineDispatcher,
    private val received: (Long) -> Unit = {},
) {
    private val sources = CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory(upstream)

    suspend fun write(piece: Piece): PieceResult =
        withContext(io) {
            val spec =
                DataSpec.Builder()
                    .setUri(uri)
                    .setKey(key)
                    .setPosition(piece.start)
                    .setLength(piece.length)
                    .setFlags(DataSpec.FLAG_ALLOW_CACHE_FRAGMENTATION)
                    .build()
            val progress = Progress(coroutineContext.job, received)
            val writer = CacheWriter(sources.createDataSource(), spec, null, progress).also { progress.writer = it }
            try {
                writer.cache()
                PieceResult.Written
            } catch (e: IOException) {
                ensureActive()
                e.result()
            }
        }
}

/**
 * What the writer reports after every read, on its own thread: the bytes it brought go to [received] (only what the
 * buffer lacks is read, so they all came over the network), and once [job] is cancelled [writer] stops, after the read
 * under way, with nothing to wait for.
 */
@OptIn(UnstableApi::class)
private class Progress(private val job: Job, private val received: (Long) -> Unit) : CacheWriter.ProgressListener {
    @Volatile var writer: CacheWriter? = null

    override fun onProgress(requestLength: Long, bytesCached: Long, newBytesCached: Long) {
        if (newBytesCached > 0) received(newBytesCached)
        if (!job.isActive) writer?.cancel()
    }
}

private const val TOO_MANY_REQUESTS = 429
private const val UNAVAILABLE = 503

/** A busy server, a refusal (a 4xx that won't come back), or a failure that may pass. */
private fun IOException.result(): PieceResult {
    val status = (this as? InvalidResponseCodeException)?.responseCode
    return when {
        status == TOO_MANY_REQUESTS || status == UNAVAILABLE -> PieceResult.Busy
        status != null && !RetryPolicy.isTransient(status) -> PieceResult.Refused
        else -> PieceResult.Failed
    }
}
