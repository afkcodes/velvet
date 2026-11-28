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
 * Night mode, dialogue boost and Velvet's own mix down to stereo in the audio sink's chain ([TunedRenderersFactory]):
 * Media3's side of [SoundShaper], which does the work. It reads 16-bit or float PCM, any channel count and rate, and
 * writes the same unless it mixes down (below); anything else passes by untouched (it says it is inactive). The sink
 * sends it only sound Velvet decodes: a bitstream passed through to a receiver never reaches its chain.
 *
 * When [stereo] says Velvet mixes down ([StereoFollowingSink] decides it before it configures the sink), a layout
 * [StereoDownmix] knows comes out as two channels of float: the mix is a sum, and 16-bit would round it again after the
 * limiter. The sink then opens its output in stereo float, as it opens it for whatever the chain writes.
 *
 * Media3 asks whether a processor is active only when the sink is configured, so it stays active and reads [tuning] for
 * every buffer: off is samples passed through as they came, and a change mid-film is heard at once, without a click.
 */
@OptIn(UnstableApi::class)
internal class SoundShapingProcessor(
    private val tuning: PlaybackTuning,
    private val stereo: StereoMix,
) : BaseAudioProcessor() {
    private var shaper: SoundShaper? = null
    private var samples = FloatArray(0)

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        when {
            inputAudioFormat.encoding !in shapedEncodings -> AudioFormat.NOT_SET
            stereo.active && StereoDownmix.knows(inputAudioFormat.channelCount) ->
                AudioFormat(inputAudioFormat.sampleRate, StereoDownmix.STEREO, C.ENCODING_PCM_FLOAT)
            else -> inputAudioFormat
        }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val shaper = shaper
        if (shaper == null) {
            // Inactive processors are passed by; should one be handed sound all the same, it goes through as it came.
            replaceOutputBuffer(inputBuffer.remaining()).put(inputBuffer).flip()
            return
        }
        val input = inputAudioFormat
        val output = outputAudioFormat
        val frames = inputBuffer.remaining() / input.bytesPerFrame
        val count = frames * input.channelCount
        if (samples.size < count) samples = FloatArray(count)
        PcmSamples.read(inputBuffer, input.encoding, samples, count)
        shaper.process(samples, frames, tuning.nightMode, tuning.dialogueBoost)
        val buffer = replaceOutputBuffer(frames * output.bytesPerFrame)
        PcmSamples.write(samples, frames * output.channelCount, output.encoding, buffer)
        buffer.flip()
    }

    // A flush comes after every configuration and seek: the shaping starts again, its delay empty.
    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        val input = inputAudioFormat
        val mixesDown = outputAudioFormat.channelCount != input.channelCount
        shaper =
            if (input.encoding in shapedEncodings) {
                SoundShaper(
                    input.sampleRate,
                    input.channelCount,
                    StereoDownmix.of(input.channelCount)?.takeIf { mixesDown },
                )
            } else {
                null
            }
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
