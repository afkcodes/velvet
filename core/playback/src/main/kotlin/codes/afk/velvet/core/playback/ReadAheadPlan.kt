package codes.afk.velvet.core.playback

import kotlin.math.max
import kotlin.math.min

/**
 * The stretch of a file the player is reading through the storage buffer, from [start] to [end] (exclusive), in a file
 * [length] bytes long. While the player's first read of a file has not yet turned into pieces, [end] is
 * [Claim.OPEN_ENDED]; [length] is [Claim.UNKNOWN] when the server didn't say. [key] names the file ([StorageKeys]).
 *
 * Media3's cache lets one reader write a stretch of a file at a time, so the read-ahead keeps out of the player's.
 */
internal data class Claim(val key: String, val start: Long, val end: Long, val length: Long) {
    /** Whether the player reads in pieces of a file of known length, so the read-ahead can work after it. */
    val inPieces: Boolean
        get() = end != OPEN_ENDED && length != UNKNOWN

    companion object {
        const val OPEN_ENDED = Long.MAX_VALUE
        const val UNKNOWN = -1L
    }
}

/** A stretch of a file, from [start] to [end] (exclusive), that the read-ahead fetches whole. */
internal data class Piece(val start: Long, val end: Long) {
    val length: Long
        get() = end - start
}

/**
 * How the read-ahead plans, as arithmetic over the cache's answers. A file is cut into pieces of [pieceBytes] from its
 * start; the player reads one piece at a time ([PieceReads]) and the read-ahead fetches whole pieces after it, each
 * connection its own, so no two ever write the same stretch. Tests use small pieces.
 */
internal class ReadAheadPlan(val pieceBytes: Long = PIECE_BYTES) {
    /** Where the piece holding [position] ends. */
    fun pieceEnd(position: Long): Long = (position / pieceBytes + 1) * pieceBytes

    /**
     * Where a first, open-ended read from [position] turns into pieces: at a piece's end at least a whole piece on, so
     * the start never waits for a second request.
     */
    fun firstPieceEnd(position: Long): Long = pieceEnd(position + pieceBytes)

    /**
     * The first piece after the player's [claim] that the cache does not hold whole ([cachedBytes] of a stretch) and no
     * connection fetches ([inFlight]), up to [aheadBytes] past where the player reads ([position]); null when
     * everything up to there is held or on its way.
     */
    fun nextPiece(
        claim: Claim,
        position: Long,
        aheadBytes: Long,
        inFlight: Set<Piece> = emptySet(),
        cachedBytes: (Long, Long) -> Long,
    ): Piece? {
        val until = min(max(position, claim.start) + aheadBytes, claim.length)
        var start = claim.end
        while (start < until) {
            val piece = Piece(start, min(start + pieceBytes, claim.length))
            val free = inFlight.none { it.start < piece.end && piece.start < it.end }
            if (free && cachedBytes(piece.start, piece.length) < piece.length) return piece
            start = piece.end
        }
        return null
    }

    /**
     * Whether [piece] is still worth fetching for a player reading at [claim] and [position]: after its claim and
     * within [aheadBytes]. A piece the player has reached, or one a seek has left behind or far ahead, is not.
     */
    fun wants(piece: Piece, claim: Claim?, position: Long, aheadBytes: Long): Boolean =
        claim != null && piece.start >= claim.end && piece.start < max(position, claim.start) + aheadBytes

    /**
     * How many bytes this file may hold in all, beside a piece the player writes itself: the budget less a piece, so
     * the least recently used rule only ever drops other films.
     */
    fun fileBudget(budgetBytes: Long): Long = budgetBytes - pieceBytes

    companion object {
        const val PIECE_BYTES: Long = 32L * 1024 * 1024

        /** How far ahead of where the player reads it fetches: 20 minutes of the media. */
        const val AHEAD_SECONDS: Long = 20L * 60

        /** How far when the media's byte rate is unknown. */
        const val UNKNOWN_RATE_AHEAD_BYTES: Long = 400L * 1000 * 1000

        // Three quarters of the budget at most are ahead; the rest keeps what was just watched, for a rewind.
        private const val AHEAD_SHARE = 3
        private const val SHARES = 4
        private const val MS_PER_SECOND = 1_000L
        private const val BITS_PER_BYTE = 8L

        /**
         * The media's bytes per second: the file's size over its length (every track counted, as they are all
         * downloaded), else the bitrate measured from its tracks' samples; null when neither is known.
         */
        fun bytesPerSecond(lengthBytes: Long, durationMs: Long?, measuredBitsPerSecond: Long?): Long? =
            when {
                lengthBytes > 0 && durationMs != null && durationMs > 0 -> lengthBytes * MS_PER_SECOND / durationMs
                measuredBitsPerSecond != null && measuredBitsPerSecond > 0 -> measuredBitsPerSecond / BITS_PER_BYTE
                else -> null
            }

        /** How many bytes to keep ahead: [AHEAD_SECONDS] of the media, within three quarters of [budgetBytes]. */
        fun aheadBytes(bytesPerSecond: Long?, budgetBytes: Long): Long =
            min(
                bytesPerSecond?.let { it * AHEAD_SECONDS } ?: UNKNOWN_RATE_AHEAD_BYTES,
                budgetBytes / SHARES * AHEAD_SHARE,
            )
    }
}
