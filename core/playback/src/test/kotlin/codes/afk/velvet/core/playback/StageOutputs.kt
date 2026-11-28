package codes.afk.velvet.core.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.AudioOutput
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioOutput
import androidx.media3.exoplayer.audio.ForwardingAudioOutputProvider
import java.nio.ByteBuffer
import java.nio.ByteOrder

// What the stage's tests play on: Media3's own sink, built as the app builds it under the stage, writing to Media3's
// own AudioTrack output, which Robolectric's AudioTrack takes whole. The output plays at once what it is given, so
// its position is what has been written: the A/V tests read the sink's clock against the frames that reached it.

/**
 * Media3's AudioTrack output, playing what it is given at once, and full ([fullAfterBytes] at most taken a write) when
 * a test wants the sink to hold back, as a real AudioTrack whose buffer is full.
 */
@OptIn(UnstableApi::class)
internal class InstantOutputs(context: Context, private val fullAfterBytes: Int = Int.MAX_VALUE) :
    ForwardingAudioOutputProvider(AudioTrackAudioOutputProvider.Builder(context).build()) {
    override fun getAudioOutput(config: AudioOutputProvider.OutputConfig): AudioOutput =
        InstantOutput(super.getAudioOutput(config), config, fullAfterBytes)
}

@OptIn(UnstableApi::class)
private class InstantOutput(
    output: AudioOutput,
    private val config: AudioOutputProvider.OutputConfig,
    private val fullAfterBytes: Int,
) : ForwardingAudioOutput(output) {
    private val frameBytes =
        if (Util.isEncodingLinearPcm(config.encoding)) {
            Util.getPcmFrameSize(config.encoding, Integer.bitCount(config.channelMask))
        } else {
            1
        }
    private var frames = 0L

    // Whole frames, as an AudioTrack takes PCM.
    private val takes = maxOf(frameBytes, fullAfterBytes / frameBytes * frameBytes)

    override fun write(buffer: ByteBuffer, encodedAccessUnitCount: Int, presentationTimeUs: Long): Boolean {
        val limit = buffer.limit()
        val before = buffer.remaining()
        if (before > takes) buffer.limit(buffer.position() + takes)
        super.write(buffer, encodedAccessUnitCount, presentationTimeUs)
        buffer.limit(limit)
        frames += (before - buffer.remaining()) / frameBytes
        return !buffer.hasRemaining()
    }

    override fun getPositionUs(): Long = Util.sampleCountToDurationUs(frames, config.sampleRate)
}

/**
 * Media3's sink as it sits under the stage in the app: float output on, nothing in its chain, its output opened on the
 * route [routes] picks (by default the system's, which Robolectric's AudioTrack answers: nothing direct unless a test
 * says so).
 */
@OptIn(UnstableApi::class)
internal fun mediaSink(
    context: Context,
    fullAfterBytes: Int = Int.MAX_VALUE,
    routes: SoundRoutes = SoundRoutes(),
): DefaultAudioSink =
    DefaultAudioSink.Builder(context)
        .setEnableFloatOutput(true)
        .setAudioProcessorChain(NoProcessing)
        .setAudioOutputProvider(RoutedOutputs(InstantOutputs(context, fullAfterBytes), routes))
        .build()

/** One write to an AudioTrack: its format and its bytes. */
internal class TrackWrite(val format: android.media.AudioFormat, val bytes: ByteArray) {
    val channels: Int
        get() = format.channelCount

    /** How many bytes a sample takes in it. */
    val sampleBytes: Int
        get() = PcmQuantizer.bytesOf(format.encoding)

    /** Its samples, as floats; only for a float track. */
    fun floats(): FloatArray {
        check(format.encoding == android.media.AudioFormat.ENCODING_PCM_FLOAT) { "Not float: ${format.encoding}" }
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return FloatArray(buffer.remaining()).also { buffer.get(it) }
    }

    /** Its samples, as the integers of a 16-, 24- or 32-bit track. */
    fun ints(): IntArray {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return IntArray(bytes.size / sampleBytes) {
            when (format.encoding) {
                android.media.AudioFormat.ENCODING_PCM_16BIT -> buffer.getShort().toInt()
                android.media.AudioFormat.ENCODING_PCM_32BIT -> buffer.getInt()
                else ->
                    (buffer.get().toInt() and 0xFF) or
                        ((buffer.get().toInt() and 0xFF) shl 8) or
                        (buffer.get().toInt() shl 16)
            }
        }
    }
}

/** The integer samples of [writes] one after the other. */
internal fun List<TrackWrite>.ints(): IntArray = flatMap { it.ints().asList() }.toIntArray()

/** The samples of [writes] one after the other, as floats. */
internal fun List<TrackWrite>.samples(): FloatArray {
    val all = map { it.floats() }
    val out = FloatArray(all.sumOf { it.size })
    var at = 0
    for (part in all) {
        System.arraycopy(part, 0, out, at, part.size)
        at += part.size
    }
    return out
}

/** How many frames [writes] carried. */
internal fun List<TrackWrite>.frames(): Int = sumOf { it.bytes.size / (it.sampleBytes * it.channels) }

/** Media3's sink ramps the sound up over its first 20 ms after every flush (DefaultAudioSink.maybeRampUpVolume). */
internal fun rampFrames(rate: Int): Int = rate / 50

/**
 * Hands [signal] (on [encoding]'s grid) to the sink in pieces of [chunk] frames, from [startUs], as a renderer does: a
 * piece it doesn't take all of is offered again, and ends the stream unless [end] is false. Configures it first unless
 * [configure] is false.
 */
@OptIn(UnstableApi::class)
internal fun AudioSink.playSignal(
    signal: Signal,
    encoding: Int = C.ENCODING_PCM_FLOAT,
    startUs: Long = 0,
    chunk: Int = 1_024,
    end: Boolean = true,
    configure: Boolean = true,
    afterPiece: (Long) -> Unit = {},
) {
    if (configure) {
        configure(AudioSink.AudioSinkConfig.Builder(Util.getPcmFormat(encoding, signal.channels, signal.rate)).build())
    }
    play()
    var frame = 0
    while (frame < signal.frames) {
        val frames = minOf(chunk, signal.frames - frame)
        val piece = signal.samples.copyOfRange(frame * signal.channels, (frame + frames) * signal.channels)
        val buffer = encodedPcm(piece, encoding)
        val timeUs = startUs + Util.sampleCountToDurationUs(frame.toLong(), signal.rate)
        var tries = 0
        while (!handleBuffer(buffer, timeUs, 1)) check(++tries < MAX_TRIES) {
            "The sink never took the piece at $frame"
        }
        frame += frames
        afterPiece(timeUs)
    }
    if (end) {
        var tries = 0
        while (!isEnded) {
            playToEndOfStream()
            check(++tries < MAX_TRIES) { "The sink never ended" }
        }
    }
}

private const val MAX_TRIES = 10_000

/** [samples] (on the encoding's grid) as a little-endian buffer of [encoding], as Media3 hands decoded sound over. */
internal fun encodedPcm(samples: FloatArray, encoding: Int): ByteBuffer {
    val put = writers.getValue(encoding)
    val buffer = ByteBuffer.allocateDirect(samples.size * 8).order(ByteOrder.LITTLE_ENDIAN)
    for (sample in samples) put(buffer, sample)
    buffer.flip()
    return buffer
}

private fun int24(sample: Float): Int = Math.round(sample * 8_388_608f)

private fun int16(sample: Float): Short = Math.round(sample * 32_768f).toShort()

// One sample of each linear encoding, written as a decoder (or a container read raw) gives it.
private val writers: Map<Int, (ByteBuffer, Float) -> Unit> =
    mapOf(
        C.ENCODING_PCM_8BIT to { b, s -> b.put((Math.round(s * 128f) + 128).toByte()) },
        C.ENCODING_PCM_16BIT to { b, s -> b.putShort(int16(s)) },
        C.ENCODING_PCM_16BIT_BIG_ENDIAN to { b, s -> b.putShort(java.lang.Short.reverseBytes(int16(s))) },
        C.ENCODING_PCM_24BIT to
            { b, s ->
                int24(s).let { b.put(it.toByte()).put((it shr 8).toByte()).put((it shr 16).toByte()) }
            },
        C.ENCODING_PCM_24BIT_BIG_ENDIAN to
            { b, s ->
                int24(s).let { b.put((it shr 16).toByte()).put((it shr 8).toByte()).put(it.toByte()) }
            },
        // 24-bit sound in 32-bit words, as FFmpeg's TrueHD decoder gives it.
        C.ENCODING_PCM_32BIT to { b, s -> b.putInt(int24(s) shl 8) },
        C.ENCODING_PCM_32BIT_BIG_ENDIAN to { b, s -> b.putInt(Integer.reverseBytes(int24(s) shl 8)) },
        C.ENCODING_PCM_FLOAT to { b, s -> b.putFloat(s) },
        C.ENCODING_PCM_FLOAT_BIG_ENDIAN to
            { b, s ->
                b.putInt(Integer.reverseBytes(java.lang.Float.floatToRawIntBits(s)))
            },
        C.ENCODING_PCM_DOUBLE to { b, s -> b.putDouble(s.toDouble()) },
        C.ENCODING_PCM_DOUBLE_BIG_ENDIAN to
            { b, s ->
                b.putLong(java.lang.Long.reverseBytes(java.lang.Double.doubleToRawLongBits(s.toDouble())))
            },
    )

/** [signal] on the grid of [bits]-bit samples, held under full scale, as a decoder of that depth gives it. */
internal fun Signal.onGrid(bits: Int): Signal {
    val steps = (1 shl (bits - 1)).toFloat()
    val grid =
        FloatArray(samples.size) { Math.round(samples[it] * steps).coerceIn(-steps.toInt(), steps.toInt() - 1) / steps }
    return Signal(grid, channels, rate)
}
