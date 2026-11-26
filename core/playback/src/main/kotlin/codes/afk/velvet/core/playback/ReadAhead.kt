package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.Cache
import codes.afk.velvet.core.common.Logger
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Downloads ahead of where the player reads, into the storage buffer, one player at a time: up to
 * [ReadAheadPlan.AHEAD_SECONDS] of the media past the piece the player holds, within the budget. It works while the
 * player is ready, playing or paused, and waits while it buffers (at the start, after a seek, after running dry), when
 * the bandwidth is the player's; so the start is as fast as without it. It follows the player: a piece the player
 * reaches, or one a seek leaves outside the window, is given up (what came is kept) and the next is chosen from where
 * the player now reads. It makes room by dropping what the player passed longest ago, so it never pushes out what is
 * ahead.
 *
 * Pieces are chosen ([ReadAheadPlan.nextPiece]) and written ([PieceWriter]) one at a time; several could be fetched at
 * once by more workers taking the pieces after those in flight.
 */
@OptIn(UnstableApi::class)
internal class ReadAhead(
    private val storage: MediaStorage,
    private val upstream: DataSource.Factory,
    private val parts: EngineParts,
    private val logger: Logger,
    private val plan: ReadAheadPlan = ReadAheadPlan(),
) {
    private var job: Job? = null

    /** The player has opened: the storage buffer is in use until [close]. */
    fun open() = storage.acquire()

    /**
     * Follows the media stored under [key] (none: an adaptive stream, not stored) at [url] while the player plays it,
     * as its [state] says, in [scope]; replaces what it followed.
     */
    fun follow(scope: CoroutineScope, key: String?, url: String, state: StateFlow<PlayerState>) {
        stop()
        if (key != null) job = scope.launch(storage.io) { Follower(key, url.toUri(), state).run() }
    }

    /** Stops following; what came stays in the storage buffer. */
    fun stop() {
        job?.cancel()
        job = null
    }

    /** The player has closed: stops, and frees the storage buffer once stopped. */
    fun close() {
        val running = job
        stop()
        storage.release(running)
    }

    private inner class Follower(val key: String, val uri: Uri, val state: StateFlow<PlayerState>) {
        private val cursor = parts.cursor

        // The player's piece while it is ready and reads this file in pieces; null otherwise.
        private val claims: Flow<Claim?> =
            combine(cursor.claim, state) { claim, now ->
                    claim?.takeIf { now.status.isReady() && it.key == key && it.inPieces }
                }
                .distinctUntilChanged()

        suspend fun run() {
            val cache = storage.cache() ?: return
            val writer = PieceWriter(cache, upstream, uri, key, storage.io)
            var backoffMs = FIRST_BACKOFF_MS
            while (true) {
                val claim = claims.filterNotNull().first()
                val window = windowFor(claim)
                publish(cache, claim, window)
                val piece =
                    plan.nextPiece(claim, cursor.position, window.aheadBytes) { start, length ->
                        cache.getCachedBytes(key, start, length)
                    }
                if (piece == null || !makeRoom(cache, claim, piece)) {
                    claims.first { it != claim }
                    continue
                }
                when (fetch(writer, piece, window)) {
                    PieceResult.Written,
                    PieceResult.GivenUp -> backoffMs = FIRST_BACKOFF_MS
                    PieceResult.Failed -> {
                        logger.debug(TAG, "a piece failed; trying again in $backoffMs ms")
                        delay(backoffMs)
                        backoffMs = min(backoffMs * 2, MAX_BACKOFF_MS)
                    }
                    PieceResult.Refused -> return
                }
            }
        }

        private fun windowFor(claim: Claim): Window {
            val rate =
                ReadAheadPlan.bytesPerSecond(claim.length, state.value.durationMs, parts.tracks.totalAverageBps())
            return Window(rate, ReadAheadPlan.aheadBytes(rate, storage.budgetBytes))
        }

        // Fetches the piece while the player still wants it, saying meanwhile that the network is busy.
        private suspend fun fetch(writer: PieceWriter, piece: Piece, window: Window): PieceResult = coroutineScope {
            var result = PieceResult.GivenUp
            val download = launch { result = writer.write(piece) }
            val watch = launch {
                claims.first { !plan.wants(piece, it, cursor.position, window.aheadBytes) }
                download.cancel()
            }
            parts.readAhead.downloading(true)
            try {
                download.join()
            } finally {
                parts.readAhead.downloading(false)
            }
            watch.cancel()
            result
        }

        /**
         * Makes room for [piece] in what this file may hold ([ReadAheadPlan.fileBudget]) by dropping what the player
         * has passed, furthest back first. False when it can't: what is held ahead fills the budget.
         */
        private fun makeRoom(cache: Cache, claim: Claim, piece: Piece): Boolean {
            val budget = plan.fileBudget(storage.budgetBytes)
            val need = piece.length - cache.getCachedBytes(key, piece.start, piece.length)
            var held = cache.getCachedBytes(key, 0, claim.length)
            for (span in cache.getCachedSpans(key)) {
                if (held + need <= budget || span.position + span.length > claim.start) break
                cache.removeSpan(span)
                held -= span.length
            }
            return held + need <= budget
        }

        /**
         * What is held ahead of where the player reads, up to the end of the read-ahead's last piece, and the buffer as
         * a whole, for the stats.
         */
        private fun publish(cache: Cache, claim: Claim, window: Window) {
            val from = max(cursor.position, claim.start)
            val until = min(plan.pieceEnd(from + window.aheadBytes - 1), claim.length)
            val bytes = cache.getCachedBytes(key, from, max(0, until - from))
            parts.storage.ahead = StorageAhead(bytes, window.bytesPerSecond?.let { bytes * MS_PER_SECOND / it })
            parts.storage.buffer = StorageDiagnostics(cache.cacheSpace, storage.budgetBytes)
        }
    }

    /** How far to read ahead: [aheadBytes], and the media's byte rate when known. */
    private class Window(val bytesPerSecond: Long?, val aheadBytes: Long)

    private companion object {
        const val TAG = "ReadAhead"
        const val FIRST_BACKOFF_MS = 2_000L
        const val MAX_BACKOFF_MS = 30_000L
        const val MS_PER_SECOND = 1_000L
    }
}

/** Ready, playing or paused: the player has what it needs, and spare bandwidth is the read-ahead's. */
private fun PlaybackStatus.isReady(): Boolean =
    this == PlaybackStatus.Ready || this == PlaybackStatus.Playing || this == PlaybackStatus.Paused
