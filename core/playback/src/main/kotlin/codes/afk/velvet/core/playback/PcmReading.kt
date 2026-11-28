package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * Decoded PCM read into floats where full scale is 1, one way for each linear encoding a decoder or a container gives.
 * Exact for every sample of up to 24 significant bits (each is a float, and divided by a power of two it stays one):
 * all 8-, 16- and 24-bit sound, and 24-bit sound in 32-bit words, as FFmpeg's TrueHD and FLAC decoders give it. A full
 * 32-bit word rounds to float's 24-bit precision (-144 dB), and a double to the nearest float. The little-endian
 * encodings are read in the buffer's own order, which Media3 keeps little-endian.
 */
@OptIn(UnstableApi::class)
internal enum class PcmReading(val encoding: Int) {
    FLOAT(C.ENCODING_PCM_FLOAT) {
        override fun read(input: ByteBuffer, into: FloatArray, count: Int) {
            for (i in 0 until count) into[i] = input.getFloat()
        }
    },
    PCM_16BIT(C.ENCODING_PCM_16BIT) {
        override fun read(input: ByteBuffer, into: FloatArray, count: Int) {
            for (i in 0 until count) into[i] = input.getShort() / SHORT_SCALE
        }
    },
    PCM_24BIT(C.ENCODING_PCM_24BIT) {
        override fun read(input: ByteBuffer, into: FloatArray, count: Int) {
            for (i in 0 until count) into[i] = int24(input, bigEndian = false) / INT24_SCALE
        }
    },
    PCM_32BIT(C.ENCODING_PCM_32BIT) {
        override fun read(input: ByteBuffer, into: FloatArray, count: Int) {
            for (i in 0 until count) into[i] = input.getInt() / INT_SCALE
        }
    },
    PCM_8BIT(C.ENCODING_PCM_8BIT) {
        override fun read(input: ByteBuffer, into: FloatArray, count: Int) {
            for (i in 0 until count) into[i] = ((input.get().toInt() and BYTE_MASK) - UNSIGNED_ZERO) / BYTE_SCALE
        }
    },
    PCM_16BIT_BIG_ENDIAN(C.ENCODING_PCM_16BIT_BIG_ENDIAN) {
        override fun read(input: ByteBuffer, into: FloatArray, count: Int) {
            for (i in 0 until count) into[i] = java.lang.Short.reverseBytes(input.getShort()) / SHORT_SCALE
        }
    },
    PCM_24BIT_BIG_ENDIAN(C.ENCODING_PCM_24BIT_BIG_ENDIAN) {
        override fun read(input: ByteBuffer, into: FloatArray, count: Int) {
            for (i in 0 until count) into[i] = int24(input, bigEndian = true) / INT24_SCALE
        }
    },
    PCM_32BIT_BIG_ENDIAN(C.ENCODING_PCM_32BIT_BIG_ENDIAN) {
        override fun read(input: ByteBuffer, into: FloatArray, count: Int) {
            for (i in 0 until count) into[i] = Integer.reverseBytes(input.getInt()) / INT_SCALE
        }
    },
    FLOAT_BIG_ENDIAN(C.ENCODING_PCM_FLOAT_BIG_ENDIAN) {
        override fun read(input: ByteBuffer, into: FloatArray, count: Int) {
            for (i in 0 until count) into[i] = java.lang.Float.intBitsToFloat(Integer.reverseBytes(input.getInt()))
        }
    },
    DOUBLE(C.ENCODING_PCM_DOUBLE) {
        override fun read(input: ByteBuffer, into: FloatArray, count: Int) {
            for (i in 0 until count) into[i] = input.getDouble().toFloat()
        }
    },
    DOUBLE_BIG_ENDIAN(C.ENCODING_PCM_DOUBLE_BIG_ENDIAN) {
        override fun read(input: ByteBuffer, into: FloatArray, count: Int) {
            for (i in 0 until count) {
                into[i] = java.lang.Double.longBitsToDouble(java.lang.Long.reverseBytes(input.getLong())).toFloat()
            }
        }
    };

    /** Reads [count] samples from [input] into [into]. */
    abstract fun read(input: ByteBuffer, into: FloatArray, count: Int)

    internal companion object {
        private const val BYTE_SCALE = 128f
        private const val SHORT_SCALE = 32_768f
        private const val INT24_SCALE = 8_388_608f
        private const val INT_SCALE = 2_147_483_648f
        private const val BYTE_MASK = 0xFF
        private const val BYTE_BITS = 8
        private const val UNSIGNED_ZERO = 128

        /** The way to read [encoding], a linear PCM `C.ENCODING_PCM_*`. */
        fun of(encoding: Int): PcmReading =
            requireNotNull(entries.firstOrNull { it.encoding == encoding }) { "Not linear PCM: $encoding" }

        // A signed 24-bit sample, its lowest byte first unless [bigEndian].
        private fun int24(input: ByteBuffer, bigEndian: Boolean): Int {
            val first = input.get().toInt()
            val second = input.get().toInt() and BYTE_MASK
            val third = input.get().toInt()
            return if (bigEndian) {
                (first shl (2 * BYTE_BITS)) or (second shl BYTE_BITS) or (third and BYTE_MASK)
            } else {
                (third shl (2 * BYTE_BITS)) or (second shl BYTE_BITS) or (first and BYTE_MASK)
            }
        }
    }
}
