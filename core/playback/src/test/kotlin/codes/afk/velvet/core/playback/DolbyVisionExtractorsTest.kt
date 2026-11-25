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
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The extractors the player reads files with: decorated only where a video track meets the sample queue. */
@OptIn(UnstableApi::class, ExperimentalApi::class)
@RunWith(RobolectricTestRunner::class)
class DolbyVisionExtractorsTest {
    private val frame = unit(slice(TRAIL, 300), enhancement(), rpu)
    private val sound = ByteArray(64) { 0x5A }
    private val ac3: Format = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AC3).build()

    /**
     * A file with one video track in [video] and one AC-3 track, one sample each; it keeps the outputs it was given.
     */
    private inner class OneSampleEach(private val video: Format) : Extractor {
        val outputs = mutableMapOf<Int, TrackOutput>()

        override fun sniff(input: ExtractorInput) = true

        override fun init(output: ExtractorOutput) {
            outputs[C.TRACK_TYPE_VIDEO] = output.track(1, C.TRACK_TYPE_VIDEO).also { it.format(video) }
            outputs[C.TRACK_TYPE_AUDIO] = output.track(2, C.TRACK_TYPE_AUDIO).also { it.format(ac3) }
            output.endTracks()
            output.seekMap(SeekMap.Unseekable(C.TIME_UNSET))
        }

        override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
            for ((type, bytes) in listOf(C.TRACK_TYPE_VIDEO to frame, C.TRACK_TYPE_AUDIO to sound)) {
                val track = outputs.getValue(type)
                track.sampleData(ParsableByteArray(bytes), bytes.size)
                track.sampleMetadata(0, C.BUFFER_FLAG_KEY_FRAME, bytes.size, 0, null)
            }
            return Extractor.RESULT_END_OF_INPUT
        }

        override fun seek(position: Long, timeUs: Long) = Unit

        override fun release() = Unit
    }

    private fun extract(video: Format): Pair<OneSampleEach, FakeExtractorOutput> {
        val file = OneSampleEach(video)
        val extractor =
            DolbyVisionExtractorsFactory({ arrayOf<Extractor>(file) }, DolbyVisionFormats.conversion())
                .createExtractors()
                .single()
        val output = FakeExtractorOutput()
        extractor.init(output)
        extractor.read(FakeExtractorInput.Builder().setData(ByteArray(0)).build(), PositionHolder())
        return file to output
    }

    @Test
    fun `a profile 7 video track reaches the player converted`() {
        val (_, output) = extract(DolbyVisionFormats.profile7)

        val video = output.trackOutputs.get(1)
        assertEquals("dvhe.08.06", video.lastFormat?.codecs)
        assertArrayEquals(unit(slice(TRAIL, 300), convertedRpu), video.getSampleData(0))
    }

    @Test
    fun `every other track writes to the player's own output, untouched and uncopied`() {
        val (file, output) = extract(DolbyVisionFormats.profile7)

        assertSame(output.trackOutputs.get(2), file.outputs[C.TRACK_TYPE_AUDIO])
        assertSame(ac3, output.trackOutputs.get(2).lastFormat)
        assertArrayEquals(sound, output.trackOutputs.get(2).getSampleData(0))
        assertTrue(output.tracksEnded)
    }

    @Test
    fun `a video track that isn't profile 7 passes through as it came`() {
        val hevc = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H265).build()

        val (_, output) = extract(hevc)

        assertSame(hevc, output.trackOutputs.get(1).lastFormat)
        assertArrayEquals(frame, output.trackOutputs.get(1).getSampleData(0))
    }

    @Test
    fun `the player's extractors are Media3's own, each decorated, and Media3 still sees which is which`() {
        val decorated = ExoPlayers.extractorsFactory(RuntimeEnvironment.getApplication(), RecordingLogger())
        val plain = DefaultExtractorsFactory().createExtractors()

        val created = decorated.createExtractors()

        assertEquals(plain.map { it.javaClass }, created.map { it.underlyingImplementation.javaClass })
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
        val factory = DolbyVisionExtractorsFactory(recording, DolbyVisionFormats.conversion())

        factory.setSubtitleParserFactory(DefaultSubtitleParserFactory())
        factory.experimentalSetCodecsToParseWithinGopSampleDependencies(C.VIDEO_CODEC_FLAG_H265)

        assertEquals(listOf("subtitles", "dependencies"), calls)
    }
}
