package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.test.utils.FakeExtractorOutput
import androidx.media3.test.utils.FakeTrackOutput
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The frame rate of a Matroska or WebM video, which Media3's own extractor never sets, as the player's extractors give
 * it: from the track's DefaultDuration, or told from its samples' times when the file has none. An MP4's, which Media3
 * reads itself, is Media3's.
 *
 * The files in `src/test/resources/frame-rate` are ffmpeg 9.1's test pattern at 64 x 36, made with `ffmpeg -f lavfi -i
 * testsrc2=size=64x36:rate=24000/1001 -frames:v 6 -c:v libx264 -preset veryfast -crf 45 -g 24 -bf 3 -pix_fmt yuv420p
 * -fflags +bitexact -flags:v +bitexact -map_metadata -1 h264-23.976.mkv`, and the same at 24, 25 and 30000/1001 and
 * into an MP4; `vp9-30.webm` at 30 with `-c:v libvpx-vp9 -b:v 0 -crf 63 -deadline realtime`. ffmpeg writes
 * DefaultDuration as 10^9 x den / num ns: 41708333, 41666666, 40000000, 33366666 and 33333333. The file without one is
 * 96 frames at 24000/1001, made the same way, with its DefaultDuration element overwritten by an EBML Void of the same
 * size; its B-frames come out of presentation order, its times rounded to the millisecond as Matroska keeps them.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class MatroskaFrameRateTest {
    private fun bytesOf(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/frame-rate/$name")) { name }.use { it.readBytes() }

    /**
     * The video track of [name] as [extractor] writes it. A format may follow another with no sample between them, as
     * one told from the samples follows the one without it.
     */
    private fun video(extractor: Extractor, name: String): FakeTrackOutput {
        val output = FakeExtractorOutput { _, type -> FakeTrackOutput(type, true) }
        val tracks = MatroskaFiles.extract(extractor, bytesOf(name), output).trackOutputs
        return (0 until tracks.size()).map(tracks::valueAt).single { it.type == C.TRACK_TYPE_VIDEO }
    }

    /** The player's extractor of the kind [kind] is, from the factory the player builds hers with. */
    private fun playerExtractor(kind: Class<out Extractor>): Extractor =
        PlayerExtractorsFactory(ChapterReadingExtractorsFactory(), DolbyVisionFormats.conversion())
            .createExtractors()
            .single { kind.isInstance(it.underlyingImplementation) }

    /** Media3's own extractor of the kind [kind] is, as the factory the player's wraps makes it. */
    private fun media3(kind: Class<out Extractor>): Extractor =
        DefaultExtractorsFactory().createExtractors().single { kind.isInstance(it) }

    private fun media3Matroska(): Extractor = media3(MatroskaExtractor::class.java)

    private fun frameRateOf(name: String): Float = checkNotNull(video(playerExtractor(), name).lastFormat).frameRate

    private fun playerExtractor(): Extractor = playerExtractor(MatroskaExtractor::class.java)

    private fun assertSameSamples(expected: FakeTrackOutput, actual: FakeTrackOutput) {
        assertEquals(expected.sampleTimesUs, actual.sampleTimesUs)
        for (sample in 0 until expected.sampleCount) {
            assertEquals(expected.getSampleFlags(sample), actual.getSampleFlags(sample))
            assertArrayEquals(expected.getSampleData(sample), actual.getSampleData(sample))
        }
    }

    @Test
    fun `Media3's own Matroska extractor gives none of these files a frame rate`() {
        val files =
            listOf(
                "h264-23.976.mkv",
                "h264-24.mkv",
                "h264-25.mkv",
                "h264-29.97.mkv",
                "vp9-30.webm",
                "h264-23.976-no-default-duration.mkv",
            )

        for (file in files) {
            assertEquals(file, Format.NO_VALUE.toFloat(), video(media3Matroska(), file).lastFormat?.frameRate)
        }
    }

    @Test
    fun `a 23·976 film's rate is its DefaultDuration of 41708333 ns`() {
        assertEquals(1e9f / 41_708_333, frameRateOf("h264-23.976.mkv"), RATE_PRECISION)
    }

    @Test
    fun `a 24 fps film's rate is its DefaultDuration of 41666666 ns`() {
        assertEquals(1e9f / 41_666_666, frameRateOf("h264-24.mkv"), RATE_PRECISION)
    }

    @Test
    fun `a 25 fps film's rate is its DefaultDuration of 40000000 ns`() {
        assertEquals(25f, frameRateOf("h264-25.mkv"), RATE_PRECISION)
    }

    @Test
    fun `a 29·97 film's rate is its DefaultDuration of 33366666 ns`() {
        assertEquals(1e9f / 33_366_666, frameRateOf("h264-29.97.mkv"), RATE_PRECISION)
    }

    @Test
    fun `a WebM video's rate is its DefaultDuration too`() {
        assertEquals(1e9f / 33_333_333, frameRateOf("vp9-30.webm"), RATE_PRECISION)
    }

    @Test
    fun `the Matroska extractor gives the rate to the track's format itself, before any sample is read`() {
        val extractor = MatroskaChapterExtractor(DefaultSubtitleParserFactory(), 0, "eng")

        val video = video(extractor, "h264-23.976.mkv")

        assertEquals(1e9f / 41_708_333, checkNotNull(video.lastFormat).frameRate, RATE_PRECISION)
    }

    @Test
    fun `a declared rate leaves the samples as Media3 writes them`() {
        val name = "h264-23.976.mkv"

        assertSameSamples(video(media3Matroska(), name), video(playerExtractor(), name))
    }

    @Test
    fun `a film without DefaultDuration is given the nominal rate its samples' times show`() {
        assertEquals(24_000f / 1001f, frameRateOf("h264-23.976-no-default-duration.mkv"))
    }

    @Test
    fun `a film whose rate is told from its samples gets every sample as Media3 writes it`() {
        val name = "h264-23.976-no-default-duration.mkv"

        val media3 = video(media3Matroska(), name)
        val player = video(playerExtractor(), name)

        assertEquals(96, player.sampleCount)
        assertSameSamples(media3, player)
    }

    @Test
    fun `an MP4's format and samples are Media3's own`() {
        val name = "h264-23.976.mp4"

        val media3 = video(media3(Mp4Extractor::class.java), name)
        val player = video(playerExtractor(Mp4Extractor::class.java), name)

        assertEquals(media3.lastFormat, player.lastFormat)
        assertEquals(24_000f / 1001f, checkNotNull(player.lastFormat).frameRate, RATE_PRECISION)
        assertSameSamples(media3, player)
    }

    private companion object {
        const val RATE_PRECISION = 1e-4f
    }
}
