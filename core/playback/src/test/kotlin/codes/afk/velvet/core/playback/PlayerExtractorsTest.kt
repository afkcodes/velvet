package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.test.utils.FakeExtractorInput
import androidx.media3.test.utils.FakeExtractorOutput
import codes.afk.velvet.core.playback.AnnexB.TRAIL
import codes.afk.velvet.core.playback.AnnexB.convertedRpu
import codes.afk.velvet.core.playback.AnnexB.enhancement
import codes.afk.velvet.core.playback.AnnexB.rpu
import codes.afk.velvet.core.playback.AnnexB.slice
import codes.afk.velvet.core.playback.AnnexB.unit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The extractors the player reads files with: decorated only where an audio or video track meets the sample queue. */
@OptIn(UnstableApi::class, ExperimentalApi::class)
@RunWith(RobolectricTestRunner::class)
class PlayerExtractorsTest {
    private val frame = unit(slice(TRAIL, 300), enhancement(), rpu)
    private val sound = ByteArray(64) { 0x5A }
    private val ac3: Format = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AC3).build()
    private val srt: Format = Format.Builder().setSampleMimeType(MimeTypes.APPLICATION_SUBRIP).build()
    private val meters = TrackMeters()

    /**
     * A file with one video track in [video], one AC-3 track and one SubRip track: each read writes one video and one
     * audio sample, a second of media after the last. It keeps the outputs it was given.
     */
    private inner class OneSampleEach(private val video: Format) : Extractor {
        val outputs = mutableMapOf<Int, TrackOutput>()
        private var timeUs = 0L

        override fun sniff(input: ExtractorInput) = true

        override fun init(output: ExtractorOutput) {
            outputs[C.TRACK_TYPE_VIDEO] = output.track(1, C.TRACK_TYPE_VIDEO).also { it.format(video) }
            outputs[C.TRACK_TYPE_AUDIO] = output.track(2, C.TRACK_TYPE_AUDIO).also { it.format(ac3) }
            outputs[C.TRACK_TYPE_TEXT] = output.track(3, C.TRACK_TYPE_TEXT).also { it.format(srt) }
            output.endTracks()
            output.seekMap(SeekMap.Unseekable(C.TIME_UNSET))
        }

        override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
            for ((type, bytes) in listOf(C.TRACK_TYPE_VIDEO to frame, C.TRACK_TYPE_AUDIO to sound)) {
                val track = outputs.getValue(type)
                track.sampleData(ParsableByteArray(bytes), bytes.size)
                track.sampleMetadata(timeUs, C.BUFFER_FLAG_KEY_FRAME, bytes.size, 0, null)
            }
            timeUs += 1_000_000
            return Extractor.RESULT_END_OF_INPUT
        }

        override fun seek(position: Long, timeUs: Long) = Unit

        override fun release() = Unit
    }

    /** The decorated extractor over a [OneSampleEach], initialised; each [read] writes one more second. */
    private inner class Extraction(video: Format) {
        val file = OneSampleEach(video)
        val extractor =
            PlayerExtractorsFactory({ arrayOf<Extractor>(file) }, DolbyVisionFormats.conversion(), meters)
                .createExtractors()
                .single()
        val output = FakeExtractorOutput().also(extractor::init)

        fun read() {
            extractor.read(FakeExtractorInput.Builder().setData(ByteArray(0)).build(), PositionHolder())
        }
    }

    private fun extract(video: Format, reads: Int = 1): Pair<OneSampleEach, FakeExtractorOutput> {
        val extraction = Extraction(video)
        repeat(reads) { extraction.read() }
        return extraction.file to extraction.output
    }

    @Test
    fun `a profile 7 video track reaches the player converted`() {
        val (_, output) = extract(DolbyVisionFormats.profile7)

        val video = output.trackOutputs.get(1)
        assertEquals("dvhe.08.06", video.lastFormat?.codecs)
        assertArrayEquals(unit(slice(TRAIL, 300), convertedRpu), video.getSampleData(0))
    }

    @Test
    fun `the sound reaches the player's own output as it came, counted on its way`() {
        val (_, output) = extract(DolbyVisionFormats.profile7)

        assertSame(ac3, output.trackOutputs.get(2).lastFormat)
        assertArrayEquals(sound, output.trackOutputs.get(2).getSampleData(0))
        assertSame(ac3, meters.of(ac3, C.TRACK_TYPE_AUDIO)?.format)
        assertTrue(output.tracksEnded)
    }

    @Test
    fun `a subtitle track writes to the player's own output, untouched, uncopied and uncounted`() {
        val (file, output) = extract(DolbyVisionFormats.profile7)

        assertSame(output.trackOutputs.get(3), file.outputs[C.TRACK_TYPE_TEXT])
        assertNull(meters.of(srt, C.TRACK_TYPE_TEXT))
    }

    @Test
    fun `each track's bitrate is measured from what reaches the player, the converted frames for profile 7`() {
        extract(DolbyVisionFormats.profile7, reads = 4)

        val converted = unit(slice(TRAIL, 300), convertedRpu).size
        val video = meters.of(DolbyVisionFormats.profile7, C.TRACK_TYPE_VIDEO)?.read()
        assertEquals(converted * 8L, video?.recentBps)
        assertEquals(sound.size * 8L, meters.of(ac3, C.TRACK_TYPE_AUDIO)?.read()?.recentBps)
    }

    @Test
    fun `a seek starts the meters on a new run of media, and the average goes on`() {
        val extraction = Extraction(DolbyVisionFormats.profile7)
        repeat(4) { extraction.read() }

        extraction.extractor.seek(0, 0)

        val audio = meters.of(ac3, C.TRACK_TYPE_AUDIO)?.read()
        assertNull(audio?.recentBps)
        assertEquals(sound.size * 4 * 8L / 3, audio?.averageBps)
    }

    @Test
    fun `a video track that isn't profile 7 passes through as it came`() {
        val hevc = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H265).build()

        val (_, output) = extract(hevc)

        assertSame(hevc, output.trackOutputs.get(1).lastFormat)
        assertArrayEquals(frame, output.trackOutputs.get(1).getSampleData(0))
    }

    @Test
    fun `a Matroska video too short to tell its frame rate from reaches the player whole at the end of the file`() {
        val matroska =
            Format.Builder()
                .setContainerMimeType(MimeTypes.VIDEO_MATROSKA)
                .setSampleMimeType(MimeTypes.VIDEO_H265)
                .build()

        val (_, output) = extract(matroska)

        val video = output.trackOutputs.get(1)
        assertEquals(1, video.sampleCount)
        assertArrayEquals(frame, video.getSampleData(0))
        assertSame(matroska, video.lastFormat)
    }

    @Test
    fun `the player's extractors are Media3's own (Matroska reading chapters), each decorated, told apart`() {
        val decorated = ExoPlayers.extractorsFactory(RuntimeEnvironment.getApplication(), RecordingLogger())
        val plain = DefaultExtractorsFactory().createExtractors()

        val created = decorated.createExtractors()

        val expected = plain.map { if (it is MatroskaExtractor) MatroskaChapterExtractor::class.java else it.javaClass }
        assertEquals(expected, created.map { it.underlyingImplementation.javaClass })
        assertTrue(created.none { it.javaClass in plain.map(Extractor::javaClass) })
    }

    @Test
    fun `what Media3 sets on the extractors reaches the factory that makes them`() {
        val calls = mutableListOf<String>()
        val recording =
            object : ExtractorsFactory {
                override fun createExtractors(): Array<Extractor> = emptyArray()

                override fun setSubtitleParserFactory(subtitleParserFactory: SubtitleParser.Factory) = apply {
                    calls += "subtitles"
                }

                override fun experimentalSetCodecsToParseWithinGopSampleDependencies(codecs: Int) = apply {
                    calls += "dependencies"
                }
            }
        val factory = PlayerExtractorsFactory(recording, DolbyVisionFormats.conversion())

        factory.setSubtitleParserFactory(DefaultSubtitleParserFactory())
        factory.experimentalSetCodecsToParseWithinGopSampleDependencies(C.VIDEO_CODEC_FLAG_H265)

        assertEquals(listOf("subtitles", "dependencies"), calls)
    }
}
