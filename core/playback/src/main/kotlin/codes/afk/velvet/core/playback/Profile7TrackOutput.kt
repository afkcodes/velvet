package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.TrackOutput
import java.io.EOFException

/**
 * A video track's samples on their way from the extractor to the sample queue. While [conversion] converts the track
 * (Dolby Vision profile 7 where a decoder takes profile 8), each sample is gathered whole as its bytes arrive, in
 * whatever chunks, and at its metadata written to [output] in its profile 8.1 form ([Profile81AccessUnit]) with its new
 * size. Any other track passes straight through: every call goes on to [output] as it came, with no copy.
 *
 * Mid-stream, one switch can be made, and only at a key frame: when libdovi fails on [MAX_FAILURES] RPUs in a row, or a
 * sample can't be read (encrypted, or with supplemental data), the track goes back to its HDR10 base layer: its
 * original format again (which [VideoRenderer] plays as the base layer, on a new decoder) and its samples as they come.
 * Until that key frame it stays converted, a frame whose RPU failed playing without one. The samples queued before stay
 * as they were written, and a track never goes from its base layer back to Dolby Vision.
 */
@OptIn(UnstableApi::class)
internal class Profile7TrackOutput(private val output: TrackOutput, private val conversion: Profile7Conversion) :
    TrackOutput {
    private val pending = SampleBytes()
    private val view = ParsableByteArray()
    // Set while the track is converted, with the format the extractor gave it.
    private var unit: Profile81AccessUnit? = null
    private var original: Format? = null
    private var failuresInARow = 0
    private var leaving = false

    override fun format(format: Format) {
        val converter = conversion.converterFor(format)
        if (converter == null) {
            stopConverting()
            output.format(format)
        } else {
            if (unit == null) unit = Profile81AccessUnit(converter)
            original = format
            output.format(Profile7Conversion.asProfile81(format, converter.library))
        }
    }

    override fun durationUs(durationUs: Long) = output.durationUs(durationUs)

    override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int =
        if (unit == null) output.sampleData(input, length, allowEndOfInput, sampleDataPart)
        else pending.append(input, length, allowEndOfInput)

    override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
        if (unit == null) output.sampleData(data, length, sampleDataPart) else pending.append(data, length)
    }

    override fun sampleMetadata(
        timeUs: Long,
        flags: Int,
        size: Int,
        offset: Int,
        cryptoData: TrackOutput.CryptoData?,
    ) {
        val unit = unit
        if (unit == null) {
            output.sampleMetadata(timeUs, flags, size, offset, cryptoData)
            return
        }
        // The sample's bytes end [offset] bytes before the last one written: those already belong to the next sample.
        val end = pending.size - offset
        val start = end - size
        val readable = cryptoData == null && flags and UNREADABLE == 0
        if (!readable) leave("a sample it can't read")
        when {
            leaving && flags and C.BUFFER_FLAG_KEY_FRAME != 0 -> backToBaseLayer(timeUs, flags, start, end, cryptoData)
            readable && start >= 0 -> converted(unit, timeUs, flags, start, end)
            else -> asItIs(timeUs, flags, start, end, cryptoData)
        }
    }

    private fun converted(unit: Profile81AccessUnit, timeUs: Long, flags: Int, start: Int, end: Int) {
        val size = unit.plan(pending.data, start, end)
        unit.write(pending.data, output)
        output.sampleMetadata(timeUs, flags, size, 0, null)
        pending.discard(end)
        when (unit.rpu) {
            RpuOutcome.CONVERTED -> failuresInARow = 0
            RpuOutcome.FAILED ->
                if (++failuresInARow == MAX_FAILURES) leave("libdovi failed on $MAX_FAILURES RPUs in a row")
            RpuOutcome.NONE -> Unit
        }
    }

    /**
     * Writes the sample as it came. Its first bytes may already be in [output], written before the track was converted
     * ([start] below 0), and so may all of it and some of the next sample's ([end] below 0 too).
     */
    private fun asItIs(timeUs: Long, flags: Int, start: Int, end: Int, cryptoData: TrackOutput.CryptoData?) {
        val written = end.coerceAtLeast(0)
        output.writeRange(view, pending.data, start.coerceAtLeast(0), written)
        output.sampleMetadata(timeUs, flags, end - start, (-end).coerceAtLeast(0), cryptoData)
        pending.discard(written)
    }

    private fun backToBaseLayer(timeUs: Long, flags: Int, start: Int, end: Int, cryptoData: TrackOutput.CryptoData?) {
        output.format(checkNotNull(original))
        asItIs(timeUs, flags, start, end, cryptoData)
        stopConverting()
    }

    /** Passes everything on from now: what is pending goes to [output], for the metadata still to come to commit. */
    private fun stopConverting() {
        output.writeRange(view, pending.data, 0, pending.size)
        pending.discard(pending.size)
        unit = null
        original = null
        failuresInARow = 0
        leaving = false
    }

    private fun leave(reason: String) {
        if (leaving) return
        leaving = true
        conversion.giveUp(reason)
    }

    companion object {
        /** RPUs that fail in a row before the track goes back to its base layer: about a second of film. */
        const val MAX_FAILURES = 24

        private const val UNREADABLE = C.BUFFER_FLAG_ENCRYPTED or C.BUFFER_FLAG_HAS_SUPPLEMENTAL_DATA
    }
}

/**
 * The bytes of the samples not yet committed, in the order they came. Its array is kept from sample to sample and grows
 * to the largest one.
 */
@OptIn(UnstableApi::class)
internal class SampleBytes {
    // Empty until a track is converted: every video track passes through here.
    var data = ByteArray(0)
        private set

    var size = 0
        private set

    /** Reads what [input] has, up to [length] bytes, as [TrackOutput.sampleData] does. */
    fun append(input: DataReader, length: Int, allowEndOfInput: Boolean): Int {
        // Some extractors ask for far more than a sample (the rest of the stream); grow by steps, not by that.
        val wanted = minOf(length, maxOf(data.size - size, READ_STEP))
        ensureCapacity(size + wanted)
        val read = input.read(data, size, wanted)
        if (read == C.RESULT_END_OF_INPUT) {
            if (allowEndOfInput) return C.RESULT_END_OF_INPUT
            throw EOFException()
        }
        size += read
        return read
    }

    fun append(source: ParsableByteArray, length: Int) {
        ensureCapacity(size + length)
        source.readBytes(data, size, length)
        size += length
    }

    /** Forgets the first [count] bytes; the rest, the next sample's first bytes if any, move to the front. */
    fun discard(count: Int) {
        data.copyInto(data, destinationOffset = 0, startIndex = count, endIndex = size)
        size -= count
    }

    private fun ensureCapacity(capacity: Int) {
        if (capacity > data.size) data = data.copyOf(maxOf(capacity, data.size * 2))
    }

    private companion object {
        const val READ_STEP = 64 * 1024
    }
}

/**
 * Writes [data] from [from] to [to] through [view], a wrapper kept for it, so that the output's copy is the only one.
 */
@OptIn(UnstableApi::class)
internal fun TrackOutput.writeRange(view: ParsableByteArray, data: ByteArray, from: Int, to: Int) {
    if (to <= from) return
    view.reset(data, to)
    view.position = from
    sampleData(view, to - from)
}
