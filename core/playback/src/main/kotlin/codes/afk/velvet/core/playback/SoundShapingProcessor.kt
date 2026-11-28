package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import java.nio.ByteBuffer

/**
 * Night mode, dialogue boost and Velvet's own mix into fewer channels, as a processor in [ShapingSink]'s chain:
 * Media3's side of [SoundShaper], which does the work. It reads any linear PCM the decoders give (16-, 24- and 32-bit,
 * float), any channel count and rate, and always writes float: the shaping computes new samples, and its look-ahead and
 * the limiter work on the decoder's own values, overshoot over full scale included. With nothing to do the float is
 * exactly the decoder's samples ([PcmReading]).
 *
 * When [mix] says Velvet mixes down ([MixFollowingSink] decides it before it configures the sink), a layout [Downmix]
 * knows comes out in the mix's channels.
 *
 * Media3 asks whether a processor is active only when the sink is configured, so it stays active and reads [tuning] for
 * every buffer: off is samples passed through as they came, and a change mid-film is heard at once, without a click.
 * The frames the shaper holds back to look ahead come out at the end of the stream (Media3's end-of-stream drain, which
 * precedes every new configuration too), so none is lost; a flush (a seek) drops them with the rest of the old sound.
 */
@OptIn(UnstableApi::class)
internal class SoundShapingProcessor(private val tuning: PlaybackTuning, private val mix: MixDown) :
    BaseAudioProcessor() {
    private var shaper: SoundShaper? = null
    private var reading = PcmReading.FLOAT
    private var drained = false
    private var input = FloatArray(0)
    private var output = FloatArray(0)

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (!Util.isEncodingLinearPcm(inputAudioFormat.encoding)) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        val channels = Downmix.of(inputAudioFormat.channelCount, mix.channels)?.outputChannels
        return AudioFormat(inputAudioFormat.sampleRate, channels ?: inputAudioFormat.channelCount, C.ENCODING_PCM_FLOAT)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val shaper = shaper
        if (shaper != null && inputBuffer.hasRemaining()) {
            val format = inputAudioFormat
            val frames = inputBuffer.remaining() / format.bytesPerFrame
            val count = frames * format.channelCount
            if (input.size < count) input = FloatArray(count)
            if (output.size < frames * shaper.outputChannels) output = FloatArray(frames * shaper.outputChannels)
            reading.read(inputBuffer, input, count)
            write(shaper.process(input, frames, output, tuning.nightMode, tuning.dialogueBoost))
        }
    }

    // Once the end of the stream has come in and all before it has gone out, what the shaper holds comes out, as
    // Media3's own processors put out their tails (TrimmingAudioProcessor).
    override fun getOutput(): ByteBuffer {
        val shaper = shaper
        if (super.isEnded() && shaper != null && !drained) {
            drained = true
            if (output.size < shaper.lookahead * shaper.outputChannels) {
                output = FloatArray(shaper.lookahead * shaper.outputChannels)
            }
            write(shaper.drain(output))
        }
        return super.getOutput()
    }

    override fun isEnded(): Boolean = super.isEnded() && (shaper == null || drained)

    private fun write(frames: Int) {
        if (frames > 0) {
            val buffer = replaceOutputBuffer(frames * outputAudioFormat.bytesPerFrame)
            for (i in 0 until frames * outputAudioFormat.channelCount) buffer.putFloat(output[i])
            buffer.flip()
        }
    }

    // A flush comes after every configuration, seek and drain: the shaping starts again, looking ahead afresh, with
    // the mix the output was configured for (the decision may have moved on since, for the next configuration). Media3
    // also flushes a processor it never configured, as it resets them.
    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        val format = inputAudioFormat
        val target = outputAudioFormat.channelCount.takeIf { it != format.channelCount }
        drained = false
        shaper =
            if (Util.isEncodingLinearPcm(format.encoding)) {
                reading = PcmReading.of(format.encoding)
                SoundShaper(format.sampleRate, format.channelCount, Downmix.of(format.channelCount, target))
            } else {
                null
            }
    }

    override fun onReset() {
        shaper = null
        drained = false
        input = FloatArray(0)
        output = FloatArray(0)
    }
}
