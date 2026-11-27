package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * Night mode and dialogue boost in the audio sink's chain ([TunedRenderersFactory]): Media3's side of [SoundShaper],
 * which does the work. It reads 16-bit or float PCM, any channel count and rate, and writes the same; anything else
 * passes by untouched (it says it is inactive). The sink sends it only sound Velvet decodes: a bitstream passed through
 * to a receiver never reaches its chain.
 *
 * Media3 asks whether a processor is active only when the sink is configured, so it stays active and reads [tuning] for
 * every buffer: off is samples passed through as they came, and a change mid-film is heard at once, without a click.
 */
@OptIn(UnstableApi::class)
internal class SoundShapingProcessor(private val tuning: PlaybackTuning) : BaseAudioProcessor() {
    private var shaper: SoundShaper? = null
    private var samples = FloatArray(0)

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding in shapedEncodings) inputAudioFormat else AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val shaper = shaper
        if (shaper == null) {
            // Inactive processors are passed by; should one be handed sound all the same, it goes through as it came.
            replaceOutputBuffer(inputBuffer.remaining()).put(inputBuffer).flip()
            return
        }
        val format = inputAudioFormat
        val frames = inputBuffer.remaining() / format.bytesPerFrame
        val count = frames * format.channelCount
        if (samples.size < count) samples = FloatArray(count)
        PcmSamples.read(inputBuffer, format.encoding, samples, count)
        shaper.process(samples, frames, tuning.nightMode, tuning.dialogueBoost)
        val output = replaceOutputBuffer(frames * format.bytesPerFrame)
        PcmSamples.write(samples, count, format.encoding, output)
        output.flip()
    }

    // A flush comes after every configuration and seek: the shaping starts again, its delay empty.
    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        val format = inputAudioFormat
        shaper = if (format.encoding in shapedEncodings) SoundShaper(format.sampleRate, format.channelCount) else null
    }

    override fun onReset() {
        shaper = null
        samples = FloatArray(0)
    }

    private companion object {
        val shapedEncodings = setOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT)
    }
}

/** PCM samples between a buffer and floats where full scale is 1, in the buffer's own byte order. */
@OptIn(UnstableApi::class)
internal object PcmSamples {
    private const val SHORT_SCALE = 32_768f

    /** Reads [count] samples of [encoding] (16-bit or float) from [input] into [into]. */
    fun read(input: ByteBuffer, encoding: Int, into: FloatArray, count: Int) {
        if (encoding == C.ENCODING_PCM_FLOAT) {
            for (i in 0 until count) into[i] = input.getFloat()
        } else {
            // Exact both ways: a 16-bit sample over 32768 is a float that times 32768 is the sample again.
            for (i in 0 until count) into[i] = input.getShort() / SHORT_SCALE
        }
    }

    /** Writes [count] of [samples] to [output] as [encoding]; 16-bit samples are rounded and held at full scale. */
    fun write(samples: FloatArray, count: Int, encoding: Int, output: ByteBuffer) {
        if (encoding == C.ENCODING_PCM_FLOAT) {
            for (i in 0 until count) output.putFloat(samples[i])
        } else {
            for (i in 0 until count) {
                val sample = (samples[i] * SHORT_SCALE).roundToInt()
                output.putShort(sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            }
        }
    }
}
