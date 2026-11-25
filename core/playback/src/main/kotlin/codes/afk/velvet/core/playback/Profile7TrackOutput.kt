package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.TrackOutput
import java.io.EOFException
import java.nio.ByteBuffer

/**
 * A video track's samples on their way from the extractor to the sample queue. While [conversion] converts the track
 * (Dolby Vision profile 7 where a decoder takes profile 8), each sample is gathered whole as its bytes arrive, in
 * whatever chunks, and at its metadata written to [output] in its profile 8.1 form ([Profile81AccessUnit]) with its new
 * size. Any other track passes straight through: every call goes on to [output] as it came, with no copy.
 *
 * A sample with supplemental data is its frame's size in four bytes, the frame, then the data (how Media3's sample
 * queue reads it). Matroska writes every sample of a track with block additions so, as many Dolby Vision remuxes have,
 * mostly with no data: its frame is converted, its size field says the new size, and the data goes on as it came.
 *
 * Mid-stream, one switch can be made, and only at a key frame: when libdovi fails on [MAX_FAILURES] RPUs in a row, or a
 * sample can't be read (encrypted, or with a size field that doesn't fit it), the track goes back to its HDR10 base
 * layer: its original format again (which [VideoRenderer] plays as the base layer, on a new decoder) and its samples as
 * they come. Until that key frame it stays converted, a frame whose RPU failed playing without one. The samples queued
 * before stay as they were written, and a track never goes from its base layer back to Dolby Vision.
 */
@OptIn(UnstableApi::class)
internal class Profile7TrackOutput(private val output: TrackOutput, private val conversion: Profile7Conversion) :
    TrackOutput {
    private val pending = SampleBytes()
    private val view = ParsableByteArray()
    private val sizeField = ParsableByteArray(SIZE_FIELD)
    private val sizeBytes = ByteBuffer.wrap(sizeField.data)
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
        val encrypted = cryptoData != null || flags and C.BUFFER_FLAG_ENCRYPTED != 0
        val frameEnd = pending.frameEnd(view, flags, encrypted, start, end)
        val readable = frameEnd >= 0
        if (!readable) leave("a sample it can't read")
        when {
            leaving && flags and C.BUFFER_FLAG_KEY_FRAME != 0 -> backToBaseLayer(timeUs, flags, start, end, cryptoData)
            readable && start >= 0 -> converted(unit, timeUs, flags, start, end, frameEnd)
            else -> asItIs(timeUs, flags, start, end, cryptoData)
        }
    }

    private fun converted(unit: Profile81AccessUnit, timeUs: Long, flags: Int, start: Int, end: Int, frameEnd: Int) {
        val supplemental = flags and C.BUFFER_FLAG_HAS_SUPPLEMENTAL_DATA != 0
        val frame = unit.plan(pending.data, if (supplemental) start + SIZE_FIELD else start, frameEnd)
        if (supplemental) {
            sizeBytes.putInt(0, frame)
            sizeField.position = 0
            output.sampleData(sizeField, SIZE_FIELD)
        }
        unit.write(pending.data, output)
        if (supplemental) output.writeRange(view, pending.data, frameEnd, end)
        val size = if (supplemental) SIZE_FIELD + frame + (end - frameEnd) else frame
        output.sampleMetadata(timeUs, flags, size, 0, null)
        pending.discard(end)
        conversion.counts.count(unit.rpu)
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
    }
}

/** The big-endian size of the frame that starts a sample with supplemental data. */
private const val SIZE_FIELD = 4

/**
 * Where the frame of the sample from [start] to [end] ends: at [end], or in a sample with supplemental data ([flags])
 * after its size field and itself. -1 when it can't be read: [encrypted], or with a size field that doesn't fit it. A
 * sample begun before the track was converted ([start] below 0) is not looked into. [view] reads the size field.
 */
@OptIn(UnstableApi::class)
private fun SampleBytes.frameEnd(view: ParsableByteArray, flags: Int, encrypted: Boolean, start: Int, end: Int): Int =
    when {
        encrypted -> -1
        flags and C.BUFFER_FLAG_HAS_SUPPLEMENTAL_DATA == 0 || start < 0 -> end
        end - start < SIZE_FIELD -> -1
        else -> {
            view.reset(data, end)
            view.position = start
            val length = view.readInt()
            if (length < 0 || length > end - start - SIZE_FIELD) -1 else start + SIZE_FIELD + length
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
