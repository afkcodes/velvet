package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.TrackOutput
import androidx.media3.test.utils.FakeTrackOutput
import kotlin.math.roundToLong
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A Matroska video without a frame rate on its way to the sample queue: its samples wait there while their times tell
 * the rate, so the first one the decoder reads carries it; anything else passes straight through.
 */
@OptIn(UnstableApi::class)
class FrameRateTrackOutputTest {
    private val matroska: Format =
        Format.Builder()
            .setId("1")
            .setContainerMimeType(MimeTypes.VIDEO_MATROSKA)
            .setSampleMimeType(MimeTypes.VIDEO_H264)
            .setWidth(1920)
            .setHeight(1080)
            .build()

    /**
     * The sample queue's side: what reaches it, in order, kept by a fake that checks every sample's bytes. A format may
     * follow another with no sample between them, as the sample queue takes it.
     */
    private class Queue : TrackOutput {
        val samples = FakeTrackOutput(C.TRACK_TYPE_VIDEO, true)
        val calls = mutableListOf<String>()

        override fun format(format: Format) {
            calls += "format ${format.frameRate}"
            samples.format(format)
        }

        override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int =
            samples.sampleData(input, length, allowEndOfInput, sampleDataPart)

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) =
            samples.sampleData(data, length, sampleDataPart)

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?,
        ) {
            calls += "sample $timeUs"
            samples.sampleMetadata(timeUs, flags, size, offset, cryptoData)
        }
    }

    private val queue = Queue()
    private val output = FrameRateTrackOutput(queue, heldBytesMax = 64 * 1024)
    private val written = mutableListOf<Pair<Long, ByteArray>>()

    /** Writes a sample at [timeUs] as an extractor does: its bytes in two parts, then its metadata. */
    private fun write(timeUs: Long, size: Int = 100) {
        val bytes = ByteArray(size) { (timeUs / 1000 + it).toByte() }
        output.sampleData(ParsableByteArray(bytes.copyOfRange(0, size / 2)), size / 2)
        output.sampleData(ParsableByteArray(bytes.copyOfRange(size / 2, size)), size - size / 2)
        val flags = if (written.isEmpty()) C.BUFFER_FLAG_KEY_FRAME else 0
        output.sampleMetadata(timeUs, flags, size, 0, null)
        written += timeUs to bytes
    }

    /** [count] frames at [rate], at their times to the millisecond, in decode order (I P B B, P B B, ...). */
    private fun frames(rate: Double, count: Int, startUs: Long = 0): List<Long> {
        val shown = List(count) { startUs + (it * 1000 / rate).roundToLong() * 1000 }
        val order = mutableListOf(0)
        for (first in 1 until count step 3) listOf(first + 2, first, first + 1)
            .filter { it < count }
            .forEach(order::add)
        return order.map(shown::get)
    }

    private fun assertQueued(expected: List<Pair<Long, ByteArray>>) {
        assertEquals(expected.map { it.first }, queue.samples.sampleTimesUs)
        expected.forEachIndexed { index, (_, bytes) -> assertArrayEquals(bytes, queue.samples.getSampleData(index)) }
    }

    @Test
    fun `a Matroska video's samples wait until their times tell the rate, which reaches the queue before them`() {
        output.format(matroska)
        val times = frames(24_000 / 1001.0, count = 90)
        times.forEach(::write)

        val rated = 24_000f / 1001f
        val first = queue.calls.indexOf("sample ${times.first()}")
        assertEquals(listOf("format -1.0", "format $rated"), queue.calls.take(first))
        assertEquals(rated, queue.samples.lastFormat?.frameRate)
        assertQueued(written)
    }

    @Test
    fun `nothing reaches the queue but the format while the rate is being told`() {
        output.format(matroska)

        frames(25.0, count = 30).forEach(::write)

        assertEquals(listOf("format -1.0"), queue.calls)
    }

    @Test
    fun `a sample whose metadata comes after the next one's first bytes reaches the queue whole`() {
        output.format(matroska)
        val first = ByteArray(80) { 1 }
        val next = ByteArray(40) { 2 }
        output.sampleData(ParsableByteArray(first), first.size)
        output.sampleData(ParsableByteArray(next.copyOfRange(0, 10)), 10)
        output.sampleMetadata(0, C.BUFFER_FLAG_KEY_FRAME, first.size, 10, null)
        output.sampleData(ParsableByteArray(next.copyOfRange(10, next.size)), next.size - 10)
        output.sampleMetadata(40_000, 0, next.size, 0, null)

        output.endOfInput()

        assertQueued(listOf(0L to first, 40_000L to next))
    }

    @Test
    fun `when the times settle on no rate the samples go on as they came, with none`() {
        output.format(matroska)
        val times = List(24) { it * 41_667L } + List(100) { 1_000_000L + it * 33_333L }

        times.forEach(::write)

        assertEquals(Format.NO_VALUE.toFloat(), queue.samples.lastFormat?.frameRate)
        assertEquals(1, queue.calls.count { it.startsWith("format") })
        assertQueued(written)
    }

    @Test
    fun `the end of the file lets the waiting samples go, with no rate`() {
        output.format(matroska)
        frames(25.0, count = 10).forEach(::write)

        output.endOfInput()

        assertEquals(Format.NO_VALUE.toFloat(), queue.samples.lastFormat?.frameRate)
        assertQueued(written)
    }

    @Test
    fun `a seek drops the waiting samples, as the queue does, and the rate is told from the new ones`() {
        output.format(matroska)
        frames(25.0, count = 20).forEach(::write)
        written.clear()

        output.seek()
        frames(24.0, count = 90, startUs = 1_200_000_000).forEach(::write)

        assertEquals(24f, queue.samples.lastFormat?.frameRate)
        assertQueued(written)
    }

    @Test
    fun `samples past the most that may wait go on as they came, with no rate`() {
        output.format(matroska)

        frames(25.0, count = 20).forEach { write(it, size = 4_000) }

        assertEquals(Format.NO_VALUE.toFloat(), queue.samples.lastFormat?.frameRate)
        assertQueued(written)
    }

    @Test
    fun `a format after the rate is told gets the rate too`() {
        output.format(matroska)
        frames(25.0, count = 80).forEach(::write)

        output.format(matroska.buildUpon().setWidth(1280).build())

        assertEquals(1280, queue.samples.lastFormat?.width)
        assertEquals(25f, queue.samples.lastFormat?.frameRate)
    }

    @Test
    fun `a new format while samples wait lets them go first, with the format they came with`() {
        output.format(matroska)
        val times = frames(25.0, count = 5)
        times.forEach(::write)

        output.format(matroska.buildUpon().setWidth(1280).build())

        assertEquals(listOf("format -1.0") + times.map { "sample $it" } + "format -1.0", queue.calls)
    }

    @Test
    fun `a Matroska video with its rate, and a video from another container, pass straight through`() {
        val rated = matroska.buildUpon().setFrameRate(23.976f).build()
        val mp4 = matroska.buildUpon().setContainerMimeType(MimeTypes.VIDEO_MP4).build()

        for (format in listOf(rated, mp4)) {
            val queue = Queue()
            val output = FrameRateTrackOutput(queue)
            output.format(format)
            output.sampleData(ParsableByteArray(ByteArray(10)), 10)
            output.sampleMetadata(0, C.BUFFER_FLAG_KEY_FRAME, 10, 0, null)

            assertEquals(listOf("format ${format.frameRate}", "sample 0"), queue.calls)
        }
    }
}
