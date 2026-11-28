package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Night mode and dialogue boost as the audio sink runs them: 16-bit and float PCM through Media3's processor API. */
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
     * Feeds [signal] 10 ms at a time as [encoding] and gives back what came out, as floats: [outChannels] of
     * [outEncoding] a frame.
     */
    private fun SoundShapingProcessor.run(
        signal: Signal,
        encoding: Int,
        outChannels: Int = signal.channels,
        outEncoding: Int = encoding,
    ): FloatArray {
        val chunk = signal.rate / 100
        val out = FloatArray(signal.frames * outChannels)
        var frame = 0
        while (frame < signal.frames) {
            val frames = minOf(chunk, signal.frames - frame)
            val input = ByteBuffer.allocateDirect(frames * signal.channels * 4).order(ByteOrder.nativeOrder())
            for (i in frame * signal.channels until (frame + frames) * signal.channels) {
                val sample = signal.samples[i]
                if (encoding == C.ENCODING_PCM_FLOAT) input.putFloat(sample) else input.putShort(shortOf(sample))
            }
            input.flip()
            queueInput(input)
            val output = getOutput()
            for (i in frame * outChannels until (frame + frames) * outChannels) {
                out[i] = if (outEncoding == C.ENCODING_PCM_FLOAT) output.getFloat() else output.getShort() / 32_768f
            }
            assertFalse(output.hasRemaining())
            frame += frames
        }
        return out
    }

    private fun shortOf(sample: Float): Short = (sample * 32_768f).roundToInt().coerceIn(-32_768, 32_767).toShort()

    @Test
    fun `16-bit and float sound is shaped, other encodings pass by`() {
        assertTrue(processor(C.ENCODING_PCM_16BIT).isActive)
        assertTrue(processor(C.ENCODING_PCM_FLOAT, channels = 8, rate = 44_100).isActive)
        assertFalse(processor(C.ENCODING_PCM_24BIT).isActive)
    }

    @Test
    fun `with both on, no output sample reaches full scale, 16-bit or float`() {
        tuning.nightMode = true
        tuning.dialogueBoost = true
        for (encoding in listOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT)) {
            for (channels in listOf(1, 2, 6, 8)) {
                val loud = Signal.tone(120.0, db = 0.0, seconds = 1.0, channels, 48_000)
                loud.samples.fill(0f, 0, loud.frameOf(0.3) * channels)

                val out = processor(encoding, channels).run(loud, encoding)

                // -1 dBFS, and for 16-bit the sample it rounds to.
                val ceiling = SoundShaper.CEILING + 1 / 32_768f
                assertTrue("$encoding, $channels ch", out.maxOf { abs(it) } <= ceiling)
            }
        }
    }

    @Test
    fun `off, 16-bit and float samples come out bit for bit, only later by the look-ahead`() {
        for (encoding in listOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT)) {
            val input = Signal.tone(997.0, db = 0.0, seconds = 0.3, channels = 2, rate = 48_000)

            val out = processor(encoding).run(input, encoding)

            val delay = SoundShaper.framesIn(SoundShaper.LOOKAHEAD_S, 48_000) * 2
            for (i in delay until out.size) {
                val sent =
                    if (encoding == C.ENCODING_PCM_FLOAT) input.samples[i - delay]
                    else shortOf(input.samples[i - delay]) / 32_768f
                assertEquals(sent.toRawBits(), out[i].toRawBits())
            }
        }
    }

    @Test
    fun `a switch is heard from the next buffer, without configuring the sink again`() {
        val processor = processor(C.ENCODING_PCM_16BIT)
        val loud = Signal.tone(1_000.0, db = -3.0, seconds = 1.0, channels = 2, rate = 48_000)

        val before = Signal(processor.run(loud, C.ENCODING_PCM_16BIT), 2, 48_000).peakDb(0.5, 1.0)
        tuning.nightMode = true
        val after = Signal(processor.run(loud, C.ENCODING_PCM_16BIT), 2, 48_000).peakDb(0.5, 1.0)

        assertEquals(-3.0, before, 0.1)
        assertTrue("$after dBFS", after < before - 6.0)
    }

    // --- Velvet's mix down
    // --------------------------------------------------------------------------------------------

    private fun outputOf(encoding: Int, channels: Int, rate: Int = 48_000): AudioFormat =
        SoundShapingProcessor(tuning, mix).configure(AudioFormat(rate, channels, encoding))

    @Test
    fun `when Velvet mixes down, 5_1 and 7_1 come out as two channels of float`() {
        mix.channels = Downmix.STEREO
        for (encoding in listOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT)) {
            for (channels in listOf(6, 8)) {
                assertEquals(AudioFormat(44_100, 2, C.ENCODING_PCM_FLOAT), outputOf(encoding, channels, 44_100))
            }
        }
    }

    @Test
    fun `when Velvet folds 7_1 into 5_1, it comes out as six channels of float`() {
        mix.channels = Downmix.FIVE_ONE
        assertEquals(AudioFormat(48_000, 6, C.ENCODING_PCM_FLOAT), outputOf(C.ENCODING_PCM_16BIT, 8))
        assertEquals(AudioFormat(48_000, 6, C.ENCODING_PCM_16BIT), outputOf(C.ENCODING_PCM_16BIT, 6))
    }

    @Test
    fun `otherwise the output format is the input's`() {
        for (channels in listOf(1, 2, 6, 8)) {
            assertEquals(AudioFormat(48_000, channels, C.ENCODING_PCM_16BIT), outputOf(C.ENCODING_PCM_16BIT, channels))
        }
        // Mixing down, but stereo, mono and a layout with height are not Velvet's to mix.
        mix.channels = Downmix.STEREO
        for (channels in listOf(1, 2, 12)) {
            assertEquals(AudioFormat(48_000, channels, C.ENCODING_PCM_16BIT), outputOf(C.ENCODING_PCM_16BIT, channels))
        }
    }

    @Test
    fun `mixed down, quiet 16-bit 5_1 comes out as the ITU mix of its samples, in float`() {
        mix.channels = Downmix.STEREO
        val input = Signal.tone(440.0, db = -20.0, seconds = 0.3, channels = 6, rate = 48_000) { 1f - it * .1f }

        val out =
            processor(C.ENCODING_PCM_16BIT, channels = 6).run(input, C.ENCODING_PCM_16BIT, 2, C.ENCODING_PCM_FLOAT)

        val h = Downmix.MINUS_3_DB
        val delay = SoundShaper.framesIn(SoundShaper.LOOKAHEAD_S, 48_000)
        for (frame in delay until input.frames) {
            val x = { c: Int -> shortOf(input.samples[(frame - delay) * 6 + c]) / 32_768f }
            assertEquals((x(0) + h * x(2) + h * x(4)).toRawBits(), out[frame * 2].toRawBits())
            assertEquals((x(1) + h * x(2) + h * x(5)).toRawBits(), out[frame * 2 + 1].toRawBits())
        }
    }

    @Test
    fun `mixed down, full-scale 16-bit 5_1 and 7_1 never come out over -1 dBFS`() {
        mix.channels = Downmix.STEREO
        for (channels in listOf(6, 8)) {
            val loud = Signal.tone(120.0, db = 0.0, seconds = 1.0, channels, 48_000)
            loud.samples.fill(0f, 0, loud.frameOf(0.3) * channels)

            val out = processor(C.ENCODING_PCM_16BIT, channels).run(loud, C.ENCODING_PCM_16BIT, 2, C.ENCODING_PCM_FLOAT)

            assertTrue("$channels ch", out.maxOf { abs(it) } <= SoundShaper.CEILING + 1e-7f)
        }
    }

    @Test
    fun `stereo and mono pass through untouched with everything off, even while Velvet mixes down`() {
        mix.channels = Downmix.STEREO
        for (encoding in listOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT)) {
            for (channels in listOf(1, 2)) {
                val input = Signal.tone(997.0, db = 0.0, seconds = 0.3, channels, rate = 48_000)

                val out = processor(encoding, channels).run(input, encoding)

                val delay = SoundShaper.framesIn(SoundShaper.LOOKAHEAD_S, 48_000) * channels
                for (i in delay until out.size) {
                    val sent =
                        if (encoding == C.ENCODING_PCM_FLOAT) input.samples[i - delay]
                        else shortOf(input.samples[i - delay]) / 32_768f
                    assertEquals(sent.toRawBits(), out[i].toRawBits())
                }
            }
        }
    }
}
