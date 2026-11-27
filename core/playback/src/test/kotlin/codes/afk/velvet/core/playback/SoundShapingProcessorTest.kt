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

    private fun processor(encoding: Int, channels: Int = 2, rate: Int = 48_000): SoundShapingProcessor =
        SoundShapingProcessor(tuning).also {
            it.configure(AudioFormat(rate, channels, encoding))
            it.flush(AudioProcessor.StreamMetadata.DEFAULT)
        }

    /** Feeds [signal] 10 ms at a time as [encoding] and gives back what came out, as floats. */
    private fun SoundShapingProcessor.run(signal: Signal, encoding: Int): FloatArray {
        val bytes = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val chunk = signal.rate / 100 * signal.channels
        val out = FloatArray(signal.samples.size)
        var at = 0
        while (at < signal.samples.size) {
            val count = minOf(chunk, signal.samples.size - at)
            val input = ByteBuffer.allocateDirect(count * bytes).order(ByteOrder.nativeOrder())
            for (i in at until at + count) {
                if (bytes == 4) input.putFloat(signal.samples[i]) else input.putShort(shortOf(signal.samples[i]))
            }
            input.flip()
            queueInput(input)
            val output = getOutput()
            for (i in at until at + count) out[i] = if (bytes == 4) output.getFloat() else output.getShort() / 32_768f
            assertFalse(output.hasRemaining())
            at += count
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
}
