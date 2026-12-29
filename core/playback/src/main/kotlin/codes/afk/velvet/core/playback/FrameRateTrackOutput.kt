package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.TrackOutput

/**
 * A video track's last stop before the sample queue ([output]), where a Matroska or WebM track whose file gives no
 * frame rate (no DefaultDuration; [MatroskaChapterExtractor] gives the one declared) is given the rate its samples'
 * times show ([FrameRateEstimate]), so that the display is matched to it from the first frame, not mid-film.
 *
 * Its format goes on at once, so the player prepares as it would, and so do its samples' bytes; their metadata waits
 * while their times are watched, about two seconds of them. Once the rate is told, the format goes on again with it,
 * then the samples, so the first one the decoder reads carries it. When no rate can be told, the samples go on as they
 * came; so they do at the end of the file ([endOfInput]), when a new format comes, and once [heldBytesMax] of them wait
 * (far less than the player buffers, so its loading never stops while they wait). A seek ([seek]) drops what waits, as
 * the sample queue has dropped their bytes, and the times are watched again from there. Once told, the rate is given to
 * every later format too. Every other track, and a format with a rate, passes straight through.
 */
@OptIn(UnstableApi::class)
internal class FrameRateTrackOutput(
    private val output: TrackOutput,
    private val heldBytesMax: Long = HELD_BYTES_MAX,
) : TrackOutput {
    private val estimate = FrameRateEstimate()
    private val held = ArrayList<HeldSample>()
    private var format: Format? = null
    private var holding = false
    // The bytes written to [output], and where the first sample waiting starts among them.
    private var written = 0L
    private var heldFrom = 0L

    override fun format(format: Format) {
        if (held.isNotEmpty()) giveUp()
        this.format = format
        val unrated = format.frameRate == Format.NO_VALUE.toFloat()
        holding = unrated && !estimate.decided && format.containerMimeType in MATROSKA
        val rate = estimate.rate
        output.format(if (unrated && rate != null) format.withFrameRate(rate) else format)
    }

    override fun durationUs(durationUs: Long) = output.durationUs(durationUs)

    override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int =
        output.sampleData(input, length, allowEndOfInput, sampleDataPart).also { if (it > 0) written += it }

    override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
        output.sampleData(data, length, sampleDataPart)
        written += length
    }

    override fun sampleMetadata(
        timeUs: Long,
        flags: Int,
        size: Int,
        offset: Int,
        cryptoData: TrackOutput.CryptoData?,
    ) {
        if (!holding) {
            output.sampleMetadata(timeUs, flags, size, offset, cryptoData)
            return
        }
        val end = written - offset
        if (held.isEmpty()) heldFrom = end - size
        held += HeldSample(timeUs, flags, size, end, cryptoData)
        estimate.add(timeUs)
        when {
            estimate.decided -> release()
            written - heldFrom > heldBytesMax -> giveUp()
        }
    }

    /** The extractor was sought: the sample queue has dropped the samples not yet read, so what waits goes too. */
    fun seek() {
        if (!holding) return
        held.clear()
        estimate.restart()
    }

    /** The file has ended: what waits goes on. */
    fun endOfInput() {
        if (holding) giveUp()
    }

    private fun giveUp() {
        estimate.giveUp()
        release()
    }

    /** Sends the format with the rate told, if one was, then the samples that waited, each where its bytes are. */
    private fun release() {
        holding = false
        val rate = estimate.rate
        val format = format
        if (rate != null && format != null) output.format(format.withFrameRate(rate))
        for (sample in held) {
            output.sampleMetadata(
                sample.timeUs,
                sample.flags,
                sample.size,
                (written - sample.end).toInt(),
                sample.crypto,
            )
        }
        held.clear()
    }

    private fun Format.withFrameRate(rate: Float): Format = buildUpon().setFrameRate(rate).build()

    /** A sample's metadata, with where its bytes end among those written. */
    private class HeldSample(
        val timeUs: Long,
        val flags: Int,
        val size: Int,
        val end: Long,
        val crypto: TrackOutput.CryptoData?,
    )

    private companion object {
        // A third of the smallest buffer the player keeps (BufferPolicy): two seconds of a 64 Mbit/s remux.
        const val HELD_BYTES_MAX = 16L * 1024 * 1024
        val MATROSKA = setOf(MimeTypes.VIDEO_MATROSKA, MimeTypes.VIDEO_WEBM)
    }
}
