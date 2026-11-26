package codes.afk.velvet.core.playback

import android.os.SystemClock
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
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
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
 * It fetches over up to [MAX_CONNECTIONS] connections at once, each its own piece ([ReadAheadPlan.nextPiece] leaves out
 * those in flight), as many as [parallel] plans for the link's host: where a server caps each connection, several are
 * faster. A server that answers busy (429 or 503), or refuses a connection while others are open, gets one from then
 * on; a link refused with none other open stops it all (the player's recovery brings a new one).
 */
@OptIn(UnstableApi::class)
internal class ReadAhead(
    private val storage: MediaStorage,
    private val upstream: DataSource.Factory,
    private val parts: EngineParts,
    private val parallel: ParallelDownloads,
    private val logger: Logger,
    private val plan: ReadAheadPlan = ReadAheadPlan(),
    private val trialMs: Long = ConnectionProbe.TRIAL_MS,
    private val elapsedMs: () -> Long = SystemClock::elapsedRealtime,
) {
    private var job: Job? = null

    /** The player has opened: the storage buffer is in use until [close]. */
    fun open() = storage.acquire()

    /**
     * Follows the media stored under [key] (none: an adaptive stream, not stored) at [url] while the player plays it,
     * as its [state] says, in [scope]; replaces what it followed. Its bookkeeping runs one step at a time on the IO
     * dispatcher, so what its connections share needs no lock; their downloads run beside it.
     */
    fun follow(scope: CoroutineScope, key: String?, url: String, state: StateFlow<PlayerState>) {
        stop()
        if (key != null) job = scope.launch(storage.io.limitedParallelism(1)) { followFile(key, url, state) }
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

    private suspend fun followFile(key: String, url: String, state: StateFlow<PlayerState>) {
        val cache = storage.cache() ?: return
        // The link's host alone, before any redirect: what parallel downloading learns by. Never the link.
        val host = TrackMapping.hostOf(url)
        val connections =
            parallel.connectionsFor(host)?.let(Connections::fixed)
                ?: Connections.probing(ConnectionProbe(trialMs), elapsedMs)
        val writer = PieceWriter(cache, upstream, url.toUri(), key, storage.io, connections::received)
        Follower(FollowedFile(key, host, cache, writer), connections, state).run()
    }

    /** The file followed: its storage [key], the [host] its link names, and where its pieces are kept and written. */
    private class FollowedFile(val key: String, val host: String?, val cache: Cache, val writer: PieceWriter)

    private inner class Follower(
        private val file: FollowedFile,
        private val connections: Connections,
        private val state: StateFlow<PlayerState>,
    ) {
        private val cursor = parts.cursor

        // The player's piece while it is ready and reads this file in pieces; null otherwise.
        private val claims: Flow<Claim?> =
            combine(cursor.claim, state) { claim, now ->
                    claim?.takeIf { now.status.isReady() && it.key == file.key && it.inPieces }
                }
                .distinctUntilChanged()

        // Shared by the connections, one step at a time: the pieces in flight, and a count of those that came back (an
        // idle connection looks again).
        private val inFlight = mutableSetOf<Piece>()
        private val returned = MutableStateFlow(0)

        suspend fun run() = coroutineScope {
            if (connections.probes) file.host?.let { host -> launch { learn(host) } }
            val setbacks = Setbacks(file.host, connections, this)
            repeat(MAX_CONNECTIONS) { index -> launch { work(index, setbacks) } }
        }

        // Keeps what the probe chose for the host, once it has.
        private suspend fun learn(host: String) {
            val best = connections.learned.filterNotNull().first()
            logger.debug(TAG, "$host serves fastest over $best connections")
            parallel.learned(host, best)
        }

        /** Connection [index]: takes the next piece no other has and fetches it, while it is wanted. */
        private suspend fun work(index: Int, setbacks: Setbacks) {
            while (true) {
                connections.wanted.first { index < it }
                if (setbacks.waitOut()) continue
                val claim = claims.filterNotNull().first()
                val window = windowFor(claim)
                publish(claim, window)
                val piece = take(claim, window)
                if (piece == null) idle(claim) else setbacks.after(fetch(piece, window, index), inFlight.isNotEmpty())
            }
        }

        // Nothing to fetch, or no room: waits until the player moves on or a piece in flight comes back.
        private suspend fun idle(claim: Claim) {
            val seen = returned.value
            combine(claims, returned) { now, back -> now != claim || back != seen }.first { it }
        }

        /** The next piece no connection fetches, with room made for it; null when there is none, or no room. */
        private fun take(claim: Claim, window: Window): Piece? {
            val piece =
                plan.nextPiece(claim, cursor.position, window.aheadBytes, inFlight) { start, length ->
                    file.cache.getCachedBytes(file.key, start, length)
                }
            if (piece == null || !makeRoom(claim, piece)) return null
            inFlight += piece
            busy()
            return piece
        }

        private fun windowFor(claim: Claim): Window {
            val rate =
                ReadAheadPlan.bytesPerSecond(claim.length, state.value.durationMs, parts.tracks.totalAverageBps())
            return Window(rate, ReadAheadPlan.aheadBytes(rate, storage.budgetBytes))
        }

        // Fetches the piece while the player still wants it and this connection is still wanted.
        private suspend fun fetch(piece: Piece, window: Window, index: Int): PieceResult = coroutineScope {
            var result = PieceResult.GivenUp
            val download = launch { result = file.writer.write(piece) }
            val watch = launch {
                combine(claims, connections.wanted) { claim, wanted ->
                        index < wanted && plan.wants(piece, claim, cursor.position, window.aheadBytes)
                    }
                    .first { !it }
                download.cancel()
            }
            try {
                download.join()
            } finally {
                watch.cancel()
                inFlight -= piece
                busy()
                returned.update { it + 1 }
            }
            result
        }

        // Tells the stats, and a probe measuring the connections, how many pieces are in flight now.
        private fun busy() {
            connections.inFlight(inFlight.size)
            parts.readAhead.downloading(inFlight.size)
        }

        /**
         * Makes room for [piece] in what this file may hold ([ReadAheadPlan.fileBudget]), counting what the pieces in
         * flight still bring, by dropping what the player has passed, furthest back first. False when it can't: what is
         * held and coming ahead fills the budget.
         */
        private fun makeRoom(claim: Claim, piece: Piece): Boolean {
            val cache = file.cache
            val budget = plan.fileBudget(storage.budgetBytes)
            val need = (inFlight + piece).sumOf { it.length - cache.getCachedBytes(file.key, it.start, it.length) }
            var held = cache.getCachedBytes(file.key, 0, claim.length)
            for (span in cache.getCachedSpans(file.key)) {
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
        private fun publish(claim: Claim, window: Window) {
            val from = max(cursor.position, claim.start)
            val until = min(plan.pieceEnd(from + window.aheadBytes - 1), claim.length)
            val bytes = file.cache.getCachedBytes(file.key, from, max(0, until - from))
            parts.storage.ahead = StorageAhead(bytes, window.bytesPerSecond?.let { bytes * MS_PER_SECOND / it })
            parts.storage.buffer = StorageDiagnostics(file.cache.cacheSpace, storage.budgetBytes)
        }
    }

    /**
     * What one file's connections ([crew]) do when a piece goes wrong. A failure pauses them all: none starts a piece
     * until the pause is over, 2 s doubling to 30 s while failures follow one another. A busy server (429, 503), or one
     * refusing a connection while another is open, also leaves its [host] one connection for the rest of the run. A
     * link refused with none other open stops them all: the player's recovery brings a new one. Called one step at a
     * time.
     */
    private inner class Setbacks(
        private val host: String?,
        private val connections: Connections,
        private val crew: CoroutineScope,
    ) {
        private var pause: Job? = null
        private var backoffMs = FIRST_BACKOFF_MS

        /** Waits out the pause under way; false when there is none. */
        suspend fun waitOut(): Boolean {
            val waiting = pause?.takeIf { it.isActive } ?: return false
            waiting.join()
            return true
        }

        /** Takes in how a piece ended; [othersInFlight] says whether other connections were fetching then. */
        fun after(result: PieceResult, othersInFlight: Boolean) {
            when (result) {
                PieceResult.Written,
                PieceResult.GivenUp -> backoffMs = FIRST_BACKOFF_MS
                PieceResult.Failed -> backOff("a piece failed")
                PieceResult.Busy -> limit("answered busy")
                PieceResult.Refused -> if (othersInFlight) limit("refused another connection") else crew.cancel()
            }
        }

        // One connection from now on, for this host for the rest of the run, after a pause.
        private fun limit(why: String) {
            connections.limit()
            host?.let {
                logger.debug(TAG, "$it $why; one connection from now on")
                parallel.limit(it)
            }
            backOff(why)
        }

        private fun backOff(why: String) {
            logger.debug(TAG, "$why; trying again in $backoffMs ms")
            val wait = backoffMs
            pause = crew.launch { delay(wait) }
            backoffMs = min(backoffMs * 2, MAX_BACKOFF_MS)
        }
    }

    /** How far to read ahead: [aheadBytes], and the media's byte rate when known. */
    private class Window(val bytesPerSecond: Long?, val aheadBytes: Long)

    companion object {
        /** The most connections a read-ahead runs at once: the most a probe tries. */
        val MAX_CONNECTIONS: Int = ConnectionProbe.TRIALS.max()

        private const val TAG = "ReadAhead"
        private const val FIRST_BACKOFF_MS = 2_000L
        private const val MAX_BACKOFF_MS = 30_000L
        private const val MS_PER_SECOND = 1_000L
    }
}

/** Ready, playing or paused: the player has what it needs, and spare bandwidth is the read-ahead's. */
private fun PlaybackStatus.isReady(): Boolean =
    this == PlaybackStatus.Ready || this == PlaybackStatus.Playing || this == PlaybackStatus.Paused
