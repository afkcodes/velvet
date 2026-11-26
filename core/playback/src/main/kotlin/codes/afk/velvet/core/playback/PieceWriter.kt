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

    /** The link was refused (a 4xx that won't come back): the player's own recovery fetches a new one. */
    Refused,
}

/**
 * Writes one piece of a file into the storage buffer from the network, leaving out what the buffer already holds
 * (Media3's [CacheWriter], blocking, on [io]). Its cache source never waits for a stretch the player is writing; a
 * failing cache fails the piece, so nothing is downloaded that goes nowhere. Cancelling the caller stops the download
 * after the read under way, and keeps what came.
 */
@OptIn(UnstableApi::class)
internal class PieceWriter(
    cache: Cache,
    upstream: DataSource.Factory,
    private val uri: Uri,
    private val key: String,
    private val io: CoroutineDispatcher,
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
            val stop = StopWhenCancelled(coroutineContext.job)
            val writer = CacheWriter(sources.createDataSource(), spec, null, stop).also { stop.writer = it }
            try {
                writer.cache()
                PieceResult.Written
            } catch (e: IOException) {
                ensureActive()
                if (e.isRefusal()) PieceResult.Refused else PieceResult.Failed
            }
        }
}

/**
 * Stops [writer] once [job] is cancelled: the writer reports after every read, on its own thread, so it stops after the
 * read under way with nothing to wait for.
 */
@OptIn(UnstableApi::class)
private class StopWhenCancelled(private val job: Job) : CacheWriter.ProgressListener {
    @Volatile var writer: CacheWriter? = null

    override fun onProgress(requestLength: Long, bytesCached: Long, newBytesCached: Long) {
        if (!job.isActive) writer?.cancel()
    }
}

private fun IOException.isRefusal(): Boolean =
    this is InvalidResponseCodeException && !RetryPolicy.isTransient(responseCode)
