package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.floor
import kotlin.math.round

/**
 * Float samples (full scale 1) into an integer [encoding] (16-, 24- or 32-bit), the last step before the output when
 * its route takes integers ([PcmRoute]). A sample already on the encoding's grid (the decoder's own value, with nothing
 * done to it) goes out exactly: a 16-bit source reaches a 16-bit output bit for bit, a 24-bit one a 24- or 32-bit
 * output. Any other (a deeper source, or anything Velvet computed: shaping, a mix, the speed, Media3's fade-in) gets
 * triangular (TPDF) dither of ±1 least significant bit before it is rounded, so what rounding loses is noise, not
 * distortion. Digital silence stays silent.
 */
@OptIn(UnstableApi::class)
internal class PcmQuantizer(val encoding: Int, seed: Long = DEFAULT_SEED) {
    private val scale =
        when (encoding) {
            C.ENCODING_PCM_16BIT -> SHORT_SCALE
            C.ENCODING_PCM_24BIT -> INT24_SCALE
            C.ENCODING_PCM_32BIT -> INT_SCALE
            else -> throw IllegalArgumentException("Not an integer encoding Velvet writes: $encoding")
        }
    private val highest = scale - 1
    private var state = seed or 1L

    /** [sample] as an integer of the encoding. */
    fun quantize(sample: Float): Int {
        val scaled = sample.toDouble() * scale
        val value = if (scaled == floor(scaled)) scaled else round(scaled + dither())
        return value.coerceIn(-scale, highest).toInt()
    }

    /** Reads every float left in [floats] and writes them to [into] in the encoding, lowest byte first. */
    fun write(floats: ByteBuffer, into: ByteBuffer) {
        when (encoding) {
            C.ENCODING_PCM_16BIT -> while (floats.hasRemaining()) into.putShort(quantize(floats.getFloat()).toShort())
            C.ENCODING_PCM_32BIT -> while (floats.hasRemaining()) into.putInt(quantize(floats.getFloat()))
            else ->
                while (floats.hasRemaining()) {
                    val value = quantize(floats.getFloat())
                    into.put(value.toByte()).put((value shr BYTE_BITS).toByte()).put((value shr 2 * BYTE_BITS).toByte())
                }
        }
    }

    // Two independent uniform values apart: triangular, from -1 to 1 LSB, centred on 0.
    private fun dither(): Double = uniform() - uniform()

    // xorshift64: fast, and plenty for dither.
    private fun uniform(): Double {
        state = state xor (state shl XOR_LEFT)
        state = state xor (state ushr XOR_RIGHT)
        state = state xor (state shl XOR_LAST)
        return (state ushr UNUSED_BITS) * UNIT
    }

    internal companion object {
        /** How many bytes a sample of [encoding] takes. */
        fun bytesOf(encoding: Int): Int =
            when (encoding) {
                C.ENCODING_PCM_16BIT -> SHORT_BYTES
                C.ENCODING_PCM_24BIT -> INT24_BYTES
                else -> FLOAT_BYTES
            }

        private const val SHORT_SCALE = 32_768.0
        private const val INT24_SCALE = 8_388_608.0
        private const val INT_SCALE = 2_147_483_648.0
        private const val SHORT_BYTES = 2
        private const val INT24_BYTES = 3
        private const val FLOAT_BYTES = 4
        private const val BYTE_BITS = 8
        private const val DEFAULT_SEED = 0x2545F4914F6CDD1DL
        private const val XOR_LEFT = 13
        private const val XOR_RIGHT = 7
        private const val XOR_LAST = 17
        private const val UNUSED_BITS = 11
        private const val UNIT = 1.0 / (1L shl 53)
    }
}
