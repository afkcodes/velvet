package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DrmInitData
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.TrackOutput
import androidx.media3.test.utils.FakeTrackOutput
import codes.afk.velvet.core.playback.AnnexB.FOUR
import codes.afk.velvet.core.playback.AnnexB.IDR
import codes.afk.velvet.core.playback.AnnexB.SPS
import codes.afk.velvet.core.playback.AnnexB.TRAIL
import codes.afk.velvet.core.playback.AnnexB.convertedRpu
import codes.afk.velvet.core.playback.AnnexB.enhancement
import codes.afk.velvet.core.playback.AnnexB.nal
import codes.afk.velvet.core.playback.AnnexB.rpu
import codes.afk.velvet.core.playback.AnnexB.slice
import codes.afk.velvet.core.playback.AnnexB.unit
import codes.afk.velvet.core.playback.DolbyVisionFormats.conversion
import codes.afk.velvet.core.playback.DolbyVisionFormats.profile7
import java.util.UUID
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A video track's samples on their way to the sample queue, converted from profile 7 to 8.1 or passed through. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class Profile7TrackOutputTest {
    private val converter = FakeRpuConverter()
    private val logger = RecordingLogger()
    // The sample queue takes formats one after the other; the fake takes them so when it deduplicates.
    private val output = FakeTrackOutput(C.TRACK_TYPE_VIDEO, true)
    private val dolbyVision = conversion(converter, logger = logger)
    private val track = Profile7TrackOutput(output, dolbyVision)

    private fun frame(seed: Int = 0) = unit(slice(TRAIL, 400, seed), enhancement(), enhancement(30), rpu)

    private fun converted(seed: Int = 0) = unit(slice(TRAIL, 400, seed), convertedRpu)

    private val keyFrame = unit(nal(SPS), slice(IDR, 500), enhancement(), rpu)

    /** Writes [bytes] as a network read hands them over, in pieces of [chunk]. */
    private fun write(bytes: ByteArray, chunk: Int = 61) {
        val reader = ChunkedReader(bytes, chunk)
        var written = 0
        while (written < bytes.size) written += track.sampleData(reader, bytes.size - written, false)
    }

    private fun sample(bytes: ByteArray, timeUs: Long, flags: Int = 0, cryptoData: TrackOutput.CryptoData? = null) {
        write(bytes)
        track.sampleMetadata(timeUs, flags, bytes.size, 0, cryptoData)
    }

    @Test
    fun `a profile 7 track is told to the decoder as profile 8_1 and marked converted`() {
        track.format(profile7)

        val format = output.lastFormat!!
        assertEquals("dvhe.08.06", format.codecs)
        assertEquals(MimeTypes.VIDEO_DOLBY_VISION, format.sampleMimeType)
        assertEquals(3840, format.width)
        assertEquals(ConvertedToProfile81(fromProfile = 7, library = "libdovi 3.4.0"), format.conversionToProfile81())
        assertEquals("profile 7 plays as 8.1, converted by libdovi 3.4.0", logger.lines.single().substringAfter(": "))
    }

    @Test
    fun `a sample that arrives in pieces is rewritten whole, with its new size, time and flags`() {
        track.format(profile7)

        sample(keyFrame, timeUs = 41_708, flags = C.BUFFER_FLAG_KEY_FRAME)
        sample(frame(), timeUs = 83_416)

        assertArrayEquals(unit(nal(SPS), slice(IDR, 500), convertedRpu), output.getSampleData(0))
        assertEquals(41_708, output.getSampleTimeUs(0))
        assertEquals(C.BUFFER_FLAG_KEY_FRAME, output.getSampleFlags(0))
        assertArrayEquals(converted(), output.getSampleData(1))
    }

    @Test
    fun `start codes written apart from their NAL units, as Matroska writes them, change nothing`() {
        track.format(profile7)
        val nals = listOf(slice(TRAIL, 400), enhancement(), enhancement(30), rpu)

        for (nal in nals) {
            track.sampleData(ParsableByteArray(FOUR), FOUR.size)
            write(nal, chunk = 33)
        }
        track.sampleMetadata(0, 0, frame().size, 0, null)

        assertArrayEquals(converted(), output.getSampleData(0))
    }

    @Test
    fun `bytes of the next sample written before this one is committed stay with the next one`() {
        track.format(profile7)
        val first = frame(seed = 1)
        val second = frame(seed = 2)

        write(first + second.copyOfRange(0, 150))
        track.sampleMetadata(1, 0, first.size, 150, null)
        write(second.copyOfRange(150, second.size))
        track.sampleMetadata(2, 0, second.size, 0, null)

        assertArrayEquals(converted(seed = 1), output.getSampleData(0))
        assertArrayEquals(converted(seed = 2), output.getSampleData(1))
    }

    @Test
    fun `a frame whose RPU can't be converted plays without it, and the next is converted again`() {
        track.format(profile7)

        converter.fails = true
        sample(frame(seed = 1), 1)
        converter.fails = false
        sample(frame(seed = 2), 2)

        assertArrayEquals(unit(slice(TRAIL, 400, seed = 1)), output.getSampleData(0))
        assertArrayEquals(converted(seed = 2), output.getSampleData(1))
    }

    @Test
    fun `the frames converted and the RPUs that failed are counted for the stats, and reset for new media`() {
        track.format(profile7)

        sample(keyFrame, 1, C.BUFFER_FLAG_KEY_FRAME)
        converter.fails = true
        sample(frame(seed = 1), 2)
        converter.fails = false
        sample(frame(seed = 2), 3)

        assertEquals(3L, dolbyVision.counts.framesConverted)
        assertEquals(1L, dolbyVision.counts.rpusFailed)
        dolbyVision.counts.reset()
        assertEquals(0L, dolbyVision.counts.framesConverted)
        assertEquals(0L, dolbyVision.counts.rpusFailed)
    }

    @Test
    fun `after failing again and again the track goes back to its base layer at the next key frame`() {
        track.format(profile7)
        converter.fails = true

        repeat(Profile7TrackOutput.MAX_FAILURES + 2) { sample(frame(seed = it), it.toLong()) }
        sample(keyFrame, 100, C.BUFFER_FLAG_KEY_FRAME)
        sample(frame(seed = 9), 101)

        // Until the key frame, frames go on converted, without their RPU; from it, the stream is as it came.
        assertEquals(Profile7TrackOutput.MAX_FAILURES + 4, output.sampleCount)
        assertArrayEquals(unit(slice(TRAIL, 400, seed = 25)), output.getSampleData(25))
        assertArrayEquals(keyFrame, output.getSampleData(26))
        assertArrayEquals(frame(seed = 9), output.getSampleData(27))
        assertSame(profile7, output.lastFormat)
        assertEquals(1, logger.lines.count { it.contains("from the next key frame") })
    }

    /**
     * A sample as Matroska writes one of a track with block additions (many Dolby Vision remuxes): its frame's size in
     * four bytes, the frame, then the supplemental data, here empty unless [extra] is given.
     */
    private fun withSupplemental(frame: ByteArray, extra: ByteArray = ByteArray(0), size: Int = frame.size) =
        byteArrayOf((size ushr 24).toByte(), (size ushr 16).toByte(), (size ushr 8).toByte(), size.toByte()) +
            frame +
            extra

    @Test
    fun `a sample with supplemental data has its frame converted, its size field rewritten and its data kept`() {
        track.format(profile7)
        val extra = byteArrayOf(0x0B, 0x0E, 0x0E, 0x0F)
        val supplemental = C.BUFFER_FLAG_HAS_SUPPLEMENTAL_DATA

        sample(withSupplemental(keyFrame), 0, C.BUFFER_FLAG_KEY_FRAME or supplemental)
        sample(withSupplemental(frame(), extra), 1, supplemental)

        assertArrayEquals(withSupplemental(unit(nal(SPS), slice(IDR, 500), convertedRpu)), output.getSampleData(0))
        assertEquals(C.BUFFER_FLAG_KEY_FRAME or supplemental, output.getSampleFlags(0))
        assertArrayEquals(withSupplemental(converted(), extra), output.getSampleData(1))
        assertEquals(supplemental, output.getSampleFlags(1))
        assertEquals(0, logger.lines.count { it.contains("base layer") })
    }

    @Test
    fun `a sample with supplemental data whose size field doesn't fit it goes as it came, and so does the track`() {
        track.format(profile7)
        val broken = withSupplemental(keyFrame, size = keyFrame.size + 1)
        val flags = C.BUFFER_FLAG_KEY_FRAME or C.BUFFER_FLAG_HAS_SUPPLEMENTAL_DATA

        sample(broken, 0, flags)
        sample(frame(), 1)

        assertArrayEquals(broken, output.getSampleData(0))
        assertArrayEquals(frame(), output.getSampleData(1))
        assertSame(profile7, output.lastFormat)
        assertEquals(1, logger.lines.count { it.contains("a sample it can't read") })
    }

    @Test
    fun `an encrypted sample passes through unconverted, and the track goes back to its base layer with it`() {
        track.format(profile7)
        val crypto = TrackOutput.CryptoData(C.CRYPTO_MODE_AES_CTR, ByteArray(16), 0, 0)

        sample(keyFrame, 0, C.BUFFER_FLAG_KEY_FRAME or C.BUFFER_FLAG_ENCRYPTED, crypto)
        sample(frame(), 1)

        assertArrayEquals(keyFrame, output.getSampleData(0))
        assertSame(crypto, output.getSampleCryptoData(0))
        assertArrayEquals(frame(), output.getSampleData(1))
        assertSame(profile7, output.lastFormat)
    }

    @Test
    fun `an encrypted track is never converted`() {
        val drm = DrmInitData(DrmInitData.SchemeData(UUID.randomUUID(), MimeTypes.VIDEO_MP4, ByteArray(4)))
        val encrypted = profile7.buildUpon().setDrmInitData(drm).build()

        track.format(encrypted)
        sample(frame(), 0)

        assertSame(encrypted, output.lastFormat)
        assertArrayEquals(frame(), output.getSampleData(0))
    }

    @Test
    fun `a track that is not profile 7 passes straight through`() {
        val hevc = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H265).setCodecs("hvc1.2.4.L153.B0").build()

        for (format in listOf(hevc, DolbyVisionFormats.of("dvhe.08.06"), DolbyVisionFormats.of("dvhe.05.06"))) {
            output.clear()
            track.format(format)
            sample(frame(), 0)

            assertSame(format, output.lastFormat)
            assertArrayEquals(frame(), output.getSampleData(0))
        }
        assertNull(converter.seen.firstOrNull())
    }
}
