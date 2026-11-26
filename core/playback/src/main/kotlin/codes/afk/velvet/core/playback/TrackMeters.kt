package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.TrackOutput
import kotlin.math.max
import kotlin.math.min

/**
 * Measures one track's bitrate from the samples its extractor writes: each sample's bytes at its media time, in buckets
 * of one second of media. The last [WINDOW_SECONDS] whole seconds give the recent rate, the fullest whole second the
 * peak, and every byte over the media time read gives the average.
 *
 * Samples arrive on the loading thread and the stats read on the main one, so every method holds the meter's lock: an
 * uncontended lock and a few array writes per sample, and nothing allocated. A seek starts a new run of media, so the
 * buckets start over; the average and peak go on. The first second of a run is only part of one, so it counts for
 * neither the recent rate nor the peak.
 */
internal class TrackMeter(val type: Int) {
    /** The format the track was last given, to tell which track this is. */
    @Volatile var format: Format? = null

    private val seconds = LongArray(BUCKETS) { NONE }
    private val bytes = LongArray(BUCKETS)
    private var latest = NONE
    private var runFirst = NONE
    private var peak = 0L
    private var totalBytes = 0L
    private var spannedUs = 0L
    private var runStartUs = NONE
    private var runEndUs = NONE

    @Synchronized
    fun add(timeUs: Long, size: Int) {
        if (timeUs < 0 || size <= 0) return
        val second = timeUs / US_PER_SECOND
        val slot = (second % BUCKETS).toInt()
        if (seconds[slot] != second) {
            retire(slot)
            seconds[slot] = second
            bytes[slot] = 0
        }
        bytes[slot] += size.toLong()
        if (runFirst == NONE) runFirst = second
        latest = max(latest, second)
        totalBytes += size
        runStartUs = if (runStartUs == NONE) timeUs else min(runStartUs, timeUs)
        runEndUs = max(runEndUs, timeUs)
    }

    /** The extractor was sought: what comes next is another part of the media. */
    @Synchronized
    fun seek() {
        for (slot in 0 until BUCKETS) retire(slot)
        seconds.fill(NONE)
        if (runStartUs != NONE) spannedUs += runEndUs - runStartUs
        latest = NONE
        runFirst = NONE
        runStartUs = NONE
        runEndUs = NONE
    }

    /** The bitrates so far; null until a whole second has been read. */
    @Synchronized
    fun read(): MeasuredBitrate? {
        var windowBytes = 0L
        var windowSeconds = 0
        var fullest = peak
        for (slot in 0 until BUCKETS) {
            if (!isWhole(seconds[slot])) continue
            fullest = max(fullest, bytes[slot])
            if (seconds[slot] >= latest - WINDOW_SECONDS) {
                windowBytes += bytes[slot]
                windowSeconds++
            }
        }
        val spanned = spannedUs + if (runStartUs == NONE) 0 else runEndUs - runStartUs
        val average = if (spanned >= US_PER_SECOND) totalBytes * BITS_PER_BYTE * US_PER_SECOND / spanned else null
        val recent = if (windowSeconds > 0) windowBytes * BITS_PER_BYTE / windowSeconds else null
        if (recent == null && average == null) return null
        return MeasuredBitrate(
            recentBps = recent,
            averageBps = average,
            peakBps = (fullest * BITS_PER_BYTE).takeIf { it > 0 },
        )
    }

    // A whole second of this run: neither the one still being read nor the part second the run began in.
    private fun isWhole(second: Long): Boolean = second != NONE && second < latest && second != runFirst

    // A bucket about to be reused: a whole second in it may be the fullest.
    private fun retire(slot: Int) {
        if (isWhole(seconds[slot])) peak = max(peak, bytes[slot])
    }

    companion object {
        /** About the last ten seconds of media make the recent rate. */
        const val WINDOW_SECONDS = 10
        private const val BUCKETS = 16
        private const val NONE = -1L
        private const val US_PER_SECOND = 1_000_000L
        private const val BITS_PER_BYTE = 8L
    }
}

/**
 * The meters of one player's audio and video tracks, for the media prepared last. Tracks are registered on the loading
 * thread as the extractor finds them and read on the main one.
 */
internal class TrackMeters {
    private val meters = ArrayList<TrackMeter>()

    @Synchronized fun register(type: Int): TrackMeter = TrackMeter(type).also { meters += it }

    /** Forgets the tracks of the media before; call it as new media is prepared. */
    @Synchronized fun clear() = meters.clear()

    /** The average bitrate of every audio and video track together, all of which a file downloads; null until known. */
    @Synchronized
    fun totalAverageBps(): Long? = meters.mapNotNull { it.read()?.averageBps }.takeIf { it.isNotEmpty() }?.sum()

    /**
     * The meter of the track in [format]: the one last given a format with its id, else the only one of its kind (a
     * container whose tracks have no ids).
     */
    @Synchronized
    fun of(format: Format, type: Int): TrackMeter? {
        val id = format.id
        if (id != null)
            meters
                .lastOrNull { it.type == type && it.format?.id == id }
                ?.let {
                    return it
                }
        return meters.singleOrNull { it.type == type }
    }
}

/**
 * A track's samples on their way to [output], each counted by [meter] at its metadata. Everything else passes straight
 * through, with no copy.
 */
@OptIn(UnstableApi::class)
internal class MeteredTrackOutput(private val output: TrackOutput, private val meter: TrackMeter) : TrackOutput {
    override fun format(format: Format) {
        meter.format = format
        output.format(format)
    }

    override fun durationUs(durationUs: Long) = output.durationUs(durationUs)

    override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int =
        output.sampleData(input, length, allowEndOfInput, sampleDataPart)

    override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) =
        output.sampleData(data, length, sampleDataPart)

    override fun sampleMetadata(
        timeUs: Long,
        flags: Int,
        size: Int,
        offset: Int,
        cryptoData: TrackOutput.CryptoData?,
    ) {
        meter.add(timeUs, size)
        output.sampleMetadata(timeUs, flags, size, offset, cryptoData)
    }

    companion object {
        /** Only the picture and the sound are measured: no one asks a subtitle track's bitrate. */
        fun measures(type: Int): Boolean = type == C.TRACK_TYPE_VIDEO || type == C.TRACK_TYPE_AUDIO
    }
}
