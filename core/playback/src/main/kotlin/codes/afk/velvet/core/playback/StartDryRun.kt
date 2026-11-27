package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.source.BundledExtractorsAdapter
import androidx.media3.extractor.DiscardingTrackOutput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import kotlin.math.max

/**
 * Reads what a player's start of a file reads, the way the player reads it, and plays nothing: [source] is the storage
 * buffer over the network, so every byte read is stored under the release's [key]. Media3's extractors, as the player
 * sets them up ([extractors]), sniff the container and read its header, and seek to its index wherever the container
 * keeps it (a Matroska file's cues, an MP4's moov at its end) as they do in the player. With the index read, the start
 * position is sought as the player seeks it ([SeekMap.getSeekPoints]), and samples are read until every video track and
 * an audio track hold the media asked for past it.
 *
 * This is what Media3's `MediaExtractorCompat` does, driven by hand: in Media3 1.11 that class lives in
 * `media3-inspector`, a library Velvet doesn't have, while the extractor adapter the player itself reads with
 * ([BundledExtractorsAdapter]) comes with the player.
 *
 * Blocking: for an IO thread. [stopped] is asked between reads, so a warm-up stops within one.
 */
@OptIn(UnstableApi::class)
internal class StartDryRun(
    private val source: DataSource,
    private val uri: Uri,
    private val key: String,
    private val extractors: ExtractorsFactory,
    private val stopped: () -> Boolean,
) {
    /** The bytes read so far: before the index was read, and after. */
    private class Read(var index: Long = 0, var media: Long = 0)

    /** How far it read: the bytes it read for the header and index, then for the media. */
    class Outcome(val indexBytes: Long, val mediaBytes: Long)

    /**
     * Reads the file's header and index, then [mediaUs] of media from [startUs] (none: 0). Throws what the network, the
     * storage or the extractors throw.
     */
    fun run(startUs: Long, mediaUs: Long): Outcome {
        val adapter = BundledExtractorsAdapter(extractors)
        val samples = SampleTimes()
        val read = Read()
        try {
            Reading(adapter, samples, read, startUs, mediaUs).run()
        } finally {
            adapter.release()
        }
        return Outcome(read.index, read.media)
    }

    /**
     * One run's reading: the opens of the file, one after another, each read until a seek or the end of what is asked.
     */
    private inner class Reading(
        private val adapter: BundledExtractorsAdapter,
        private val samples: SampleTimes,
        private val read: Read,
        private val startUs: Long,
        private val mediaUs: Long,
    ) {
        private val holder = PositionHolder()
        private var position = 0L
        private var pendingSeekUs: Long? = null
        private var targetUs: Long? = null
        private var done = false

        fun run() {
            while (!done && !stopped()) {
                val length = source.open(DataSpec.Builder().setUri(uri).setPosition(position).setKey(key).build())
                val end = if (length == C.LENGTH_UNSET.toLong()) C.LENGTH_UNSET.toLong() else position + length
                var result = Extractor.RESULT_CONTINUE
                try {
                    adapter.init(
                        Counting(source, read) { targetUs != null },
                        uri,
                        source.responseHeaders,
                        position,
                        end,
                        samples,
                    )
                    pendingSeekUs?.let { adapter.seek(position, it) }
                    pendingSeekUs = null
                    result = readUntilSeek()
                } finally {
                    position = nextPosition(result)
                    source.close()
                }
                if (result == Extractor.RESULT_END_OF_INPUT) done = true
            }
        }

        private fun readUntilSeek(): Int {
            var result = Extractor.RESULT_CONTINUE
            while (result == Extractor.RESULT_CONTINUE && !done && !stopped()) {
                result = adapter.read(holder)
                if (targetUs == null && samples.indexed) result = afterIndex(result)
                done = done || targetUs?.let(samples::reached) == true || overLimit()
            }
            return result
        }

        // The index is read: what follows is the media from the start position, sought as the player seeks it; with no
        // media asked for, that is all.
        private fun afterIndex(result: Int): Int {
            done = mediaUs <= 0
            if (!done) targetUs = startUs + mediaUs
            val seekPoint = samples.seekPointFor(startUs)?.takeUnless { done } ?: return result
            holder.position = seekPoint
            pendingSeekUs = startUs
            samples.forget()
            return Extractor.RESULT_SEEK
        }

        private fun nextPosition(result: Int): Long =
            if (result == Extractor.RESULT_SEEK) holder.position
            else adapter.currentInputPosition.takeIf { it != C.INDEX_UNSET.toLong() } ?: position

        private fun overLimit(): Boolean = read.index > INDEX_BYTES || read.media > MEDIA_BYTES
    }

    /** Counts what the extractors read from [source]: for the media once [inMedia] says so, else for the index. */
    private class Counting(private val source: DataReader, private val read: Read, private val inMedia: () -> Boolean) :
        DataReader {
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            source.read(buffer, offset, length).also { bytes ->
                if (bytes > 0) {
                    if (inMedia()) read.media += bytes else read.index += bytes
                }
            }
    }

    /**
     * The tracks and index the extractors found, and how far into the media each audio and video track has read: the
     * samples themselves are thrown away.
     */
    private class SampleTimes : ExtractorOutput {
        private val tracks = HashMap<Int, Samples>()
        private var seekMap: SeekMap? = null
        private var tracksEnded = false

        /** Whether the tracks and the index are known: the player would be prepared now. */
        val indexed: Boolean
            get() = seekMap != null && tracksEnded

        override fun track(id: Int, type: Int): TrackOutput = tracks.getOrPut(id) { Samples(type) }

        override fun endTracks() {
            tracksEnded = true
        }

        override fun seekMap(seekMap: SeekMap) {
            this.seekMap = seekMap
        }

        /**
         * Where the player would read from to start at [startUs]; null from the beginning, or in a file it can't seek.
         */
        fun seekPointFor(startUs: Long): Long? =
            seekMap?.takeIf { startUs > 0 && it.isSeekable }?.getSeekPoints(startUs)?.first?.position

        /** A seek: what was read before it doesn't count. */
        fun forget() = tracks.values.forEach { it.lastUs = Long.MIN_VALUE }

        /** Whether every video track and an audio track have read to [timeUs]: the start's media is in. */
        fun reached(timeUs: Long): Boolean {
            val video = tracks.values.filter { it.type == C.TRACK_TYPE_VIDEO }
            val audio = tracks.values.filter { it.type == C.TRACK_TYPE_AUDIO }
            return video.all { it.lastUs >= timeUs } && (audio.isEmpty() || audio.any { it.lastUs >= timeUs })
        }
    }

    /** One track's samples, thrown away as they are read; [lastUs] is the latest time read. */
    private class Samples(var type: Int) : TrackOutput {
        private val discard = DiscardingTrackOutput()
        var lastUs = Long.MIN_VALUE

        override fun format(format: Format) {
            if (type == C.TRACK_TYPE_UNKNOWN) type = MimeTypes.getTrackType(format.sampleMimeType)
        }

        override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int =
            discard.sampleData(input, length, allowEndOfInput, sampleDataPart)

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) =
            discard.sampleData(data, length, sampleDataPart)

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?,
        ) {
            lastUs = max(lastUs, timeUs)
        }
    }

    companion object {
        /** About the media a start reads before it plays: twice the player's start buffer, and a little more. */
        const val MEDIA_US: Long = 5_000_000L

        /** The most a start's header and index may take: a long film's MP4 index runs to tens of megabytes. */
        const val INDEX_BYTES: Long = 32L * 1024 * 1024

        /** The most its first seconds of media may take: about 5 s of the heaviest remux. */
        const val MEDIA_BYTES: Long = 48L * 1024 * 1024
    }
}
