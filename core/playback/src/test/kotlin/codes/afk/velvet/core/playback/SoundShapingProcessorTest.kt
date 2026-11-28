package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Night mode, dialogue boost and the mix as the stage runs them: every linear PCM encoding a decoder gives, through
 * Media3's processor API, out as float.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class SoundShapingProcessorTest {
    private val tuning = PlaybackTuning()
    private val mix = MixDown()

    private fun processor(encoding: Int, channels: Int = 2, rate: Int = 48_000): SoundShapingProcessor =
        SoundShapingProcessor(tuning, mix).also {
            it.configure(AudioFormat(rate, channels, encoding))
            it.flush(AudioProcessor.StreamMetadata.DEFAULT)
        }

    /**
     * Feeds [signal] 10 ms at a time as [encoding], ends the stream unless [end] is false, and gives back all that came
     * out, as floats of [outChannels] a frame.
     */
    private fun SoundShapingProcessor.run(
        signal: Signal,
        encoding: Int,
        outChannels: Int = signal.channels,
        end: Boolean = true,
    ): Signal {
        val chunk = signal.rate / 100
        val out = ArrayList<Float>()
        var frame = 0
        while (frame < signal.frames) {
            val frames = minOf(chunk, signal.frames - frame)
            val samples = signal.samples.copyOfRange(frame * signal.channels, (frame + frames) * signal.channels)
            queueInput(encodedPcm(samples, encoding))
            collect(out)
            frame += frames
        }
        if (end) {
            queueEndOfStream()
            collect(out)
            assertTrue(isEnded)
        }
        return Signal(out.toFloatArray(), outChannels, signal.rate)
    }

    private fun SoundShapingProcessor.collect(into: MutableList<Float>) {
        val output = getOutput()
        while (output.hasRemaining()) into += output.getFloat()
    }

    @Test
    fun `every linear PCM encoding is shaped and comes out as float, anything else is refused`() {
        for (encoding in encodings.keys) {
            val processor = SoundShapingProcessor(tuning, mix)
            val format = processor.configure(AudioFormat(44_100, 6, encoding))

            assertTrue(processor.isActive)
            assertEquals(AudioFormat(44_100, 6, C.ENCODING_PCM_FLOAT), format)
        }
        assertThrows(AudioProcessor.UnhandledAudioFormatException::class.java) {
            SoundShapingProcessor(tuning, mix).configure(AudioFormat(48_000, 6, C.ENCODING_AC3))
        }
    }

    @Test
    fun `off, every encoding comes out as exactly its samples in float, none later and none lost`() {
        for ((encoding, sampleBits) in encodings) {
            val input = Signal.tone(997.0, db = 0.0, seconds = 0.3, channels = 2, rate = 48_000).onGrid(sampleBits)
            // Each encoding's most negative sample, -1 exactly in float.
            input.samples[0] = -1f

            val out = processor(encoding).run(input, encoding)

            assertEquals("$encoding", input.samples.size, out.samples.size)
            for (i in input.samples.indices) {
                assertEquals("$encoding at $i", input.samples[i].toRawBits(), out.samples[i].toRawBits())
            }
        }
    }

    @Test
    fun `with both on, no output sample reaches full scale, whatever the encoding`() {
        tuning.nightMode = true
        tuning.dialogueBoost = true
        for (encoding in listOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_24BIT, C.ENCODING_PCM_FLOAT)) {
            for (channels in listOf(1, 2, 6, 8)) {
                val loud = Signal.tone(120.0, db = 0.0, seconds = 1.0, channels, 48_000)
                loud.samples.fill(0f, 0, loud.frameOf(0.3) * channels)

                val out = processor(encoding, channels).run(loud, encoding)

                assertTrue("$encoding, $channels ch", out.samples.maxOf { abs(it) } <= SoundShaper.CEILING + 1e-6f)
            }
        }
    }

    @Test
    fun `float over full scale goes through the limiter to -1 dBFS, never clamped before it`() {
        // Sintel's AC-3 centre decodes to +0.84 dBFS: the overshoot is the decoder's, carried in float.
        val input = Signal.tone(1_000.0, db = 0.84, seconds = 0.5, channels = 6, rate = 48_000)

        val out = processor(C.ENCODING_PCM_FLOAT, channels = 6).run(input, C.ENCODING_PCM_FLOAT)

        assertEquals(Signal.dbOf(SoundShaper.CEILING.toDouble()), out.peakDb(0.0, 0.5), 0.01)
    }

    @Test
    fun `a switch is heard from the next buffer, without configuring the sink again`() {
        val processor = processor(C.ENCODING_PCM_16BIT)
        val loud = Signal.tone(1_000.0, db = -3.0, seconds = 1.0, channels = 2, rate = 48_000).onGrid(16)

        val before = processor.run(loud, C.ENCODING_PCM_16BIT, end = false).peakDb(0.5, 0.9)
        tuning.nightMode = true
        val after = processor.run(loud, C.ENCODING_PCM_16BIT).peakDb(0.5, 0.9)

        assertEquals(-3.0, before, 0.1)
        assertTrue("$after dBFS", after < before - 6.0)
    }

    // --- Velvet's mixes ---------------------------------------------------------------------------------------------

    private fun outputOf(encoding: Int, channels: Int, rate: Int = 48_000): AudioFormat =
        SoundShapingProcessor(tuning, mix).configure(AudioFormat(rate, channels, encoding))

    @Test
    fun `when Velvet mixes to stereo, 5_1 and 7_1 come out as two channels of float`() {
        mix.channels = Downmix.STEREO
        for (encoding in listOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_24BIT, C.ENCODING_PCM_FLOAT)) {
            for (channels in listOf(6, 8)) {
                assertEquals(AudioFormat(44_100, 2, C.ENCODING_PCM_FLOAT), outputOf(encoding, channels, 44_100))
            }
        }
    }

    @Test
    fun `when Velvet folds 7_1 into 5_1, it comes out as six channels of float, and nothing else is folded`() {
        mix.channels = Downmix.FIVE_ONE
        assertEquals(AudioFormat(48_000, 6, C.ENCODING_PCM_FLOAT), outputOf(C.ENCODING_PCM_24BIT, 8))
        for (channels in listOf(2, 6, 7)) {
            assertEquals(AudioFormat(48_000, channels, C.ENCODING_PCM_FLOAT), outputOf(C.ENCODING_PCM_24BIT, channels))
        }
    }

    @Test
    fun `otherwise the layout is the input's`() {
        for (channels in listOf(1, 2, 6, 8)) {
            assertEquals(AudioFormat(48_000, channels, C.ENCODING_PCM_FLOAT), outputOf(C.ENCODING_PCM_16BIT, channels))
        }
        // Mixing down, but stereo, mono and a layout with height are not Velvet's to mix.
        mix.channels = Downmix.STEREO
        for (channels in listOf(1, 2, 12)) {
            assertEquals(AudioFormat(48_000, channels, C.ENCODING_PCM_FLOAT), outputOf(C.ENCODING_PCM_16BIT, channels))
        }
    }

    @Test
    fun `mixed down, quiet 16-bit 5_1 comes out as the ITU mix of its samples, in float, never later`() {
        mix.channels = Downmix.STEREO
        val input =
            Signal.tone(440.0, db = -20.0, seconds = 0.3, channels = 6, rate = 48_000) { 1f - it * .1f }.onGrid(16)

        val out = processor(C.ENCODING_PCM_16BIT, channels = 6).run(input, C.ENCODING_PCM_16BIT, outChannels = 2)

        val h = Downmix.MINUS_3_DB
        assertEquals(input.frames, out.frames)
        for (frame in 0 until input.frames) {
            val x = { c: Int -> input.samples[frame * 6 + c] }
            assertEquals((x(0) + h * x(2) + h * x(4)).toRawBits(), out.samples[frame * 2].toRawBits())
            assertEquals((x(1) + h * x(2) + h * x(5)).toRawBits(), out.samples[frame * 2 + 1].toRawBits())
        }
    }

    @Test
    fun `mixed down, full-scale 5_1 and 7_1 never come out over -1 dBFS`() {
        mix.channels = Downmix.STEREO
        for (channels in listOf(6, 8)) {
            val loud = Signal.tone(120.0, db = 0.0, seconds = 1.0, channels, 48_000)
            loud.samples.fill(0f, 0, loud.frameOf(0.3) * channels)

            val out = processor(C.ENCODING_PCM_FLOAT, channels).run(loud, C.ENCODING_PCM_FLOAT, outChannels = 2)

            assertTrue("$channels ch", out.samples.maxOf { abs(it) } <= SoundShaper.CEILING + 1e-7f)
        }
    }

    @Test
    fun `the mix it was configured for holds until the next configuration, whatever the decision says meanwhile`() {
        mix.channels = Downmix.STEREO
        val processor = processor(C.ENCODING_PCM_16BIT, channels = 6)
        mix.channels = null
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val input = Signal.tone(440.0, db = -20.0, seconds = 0.1, channels = 6, rate = 48_000)

        val out = processor.run(input, C.ENCODING_PCM_16BIT, outChannels = 2)

        assertEquals(input.frames, out.frames)
    }

    @Test
    fun `stereo and mono pass through untouched with everything off, even while Velvet mixes down`() {
        mix.channels = Downmix.STEREO
        for (encoding in listOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT)) {
            for (channels in listOf(1, 2)) {
                val input = Signal.tone(997.0, db = 0.0, seconds = 0.3, channels, rate = 48_000).onGrid(16)

                val out = processor(encoding, channels).run(input, encoding)

                for (i in input.samples.indices) assertEquals(input.samples[i].toRawBits(), out.samples[i].toRawBits())
            }
        }
    }

    private companion object {
        /** Every linear PCM encoding, with the bits its samples carry. */
        val encodings =
            mapOf(
                C.ENCODING_PCM_8BIT to 8,
                C.ENCODING_PCM_16BIT to 16,
                C.ENCODING_PCM_16BIT_BIG_ENDIAN to 16,
                C.ENCODING_PCM_24BIT to 24,
                C.ENCODING_PCM_24BIT_BIG_ENDIAN to 24,
                C.ENCODING_PCM_32BIT to 24,
                C.ENCODING_PCM_32BIT_BIG_ENDIAN to 24,
                C.ENCODING_PCM_FLOAT to 24,
                C.ENCODING_PCM_FLOAT_BIG_ENDIAN to 24,
                C.ENCODING_PCM_DOUBLE to 24,
                C.ENCODING_PCM_DOUBLE_BIG_ENDIAN to 24,
            )
    }
}
