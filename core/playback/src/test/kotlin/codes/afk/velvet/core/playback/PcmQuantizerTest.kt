package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.roundToLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Float into integers for a direct route: exact where it can be, TPDF-dithered by a least significant bit where not.
 */
@OptIn(UnstableApi::class)
class PcmQuantizerTest {
    private val depths = mapOf(C.ENCODING_PCM_16BIT to 16, C.ENCODING_PCM_24BIT to 24, C.ENCODING_PCM_32BIT to 32)

    @Test
    fun `a sample on the encoding's grid goes out exactly, so a source of that depth or less is bit for bit`() {
        for ((encoding, bits) in depths) {
            val quantizer = PcmQuantizer(encoding)
            val steps = 1L shl (bits - 1)
            // Every 16-bit value is on every grid; 24-bit ones are on the 24- and 32-bit grids.
            for (sourceBits in listOf(16, 24).filter { it <= bits }) {
                val sourceSteps = 1 shl (sourceBits - 1)
                for (value in listOf(-sourceSteps, -sourceSteps / 3, -1, 0, 1, sourceSteps / 7, sourceSteps - 1)) {
                    val sample = value.toFloat() / sourceSteps
                    assertEquals(
                        "$bits-bit, $value of $sourceBits",
                        value * (steps / sourceSteps),
                        quantizer.quantize(sample).toLong(),
                    )
                }
            }
        }
    }

    @Test
    fun `off the grid it is dithered, within a least significant bit and a half, centred, never the same rounding`() {
        for ((encoding, bits) in listOf(C.ENCODING_PCM_16BIT to 16, C.ENCODING_PCM_24BIT to 24)) {
            val quantizer = PcmQuantizer(encoding)
            val steps = (1L shl (bits - 1)).toDouble()
            // A quiet sine, off the grid: what a mix, a gain or the speed gives.
            val errors =
                (0 until 48_000).map { i ->
                    val sample = (0.001 * kotlin.math.sin(i * 0.0137) + 0.3 / steps).toFloat()
                    quantizer.quantize(sample) - sample.toDouble() * steps
                }

            // TPDF of ±1 LSB, then rounding: never 1.5 LSB away, no bias, and a variance of 1/6 + 1/12 LSB².
            assertTrue("$bits-bit", errors.all { abs(it) < 1.5 })
            assertEquals("$bits-bit mean", 0.0, errors.average(), 0.02)
            assertEquals("$bits-bit variance", 0.25, errors.sumOf { it * it } / errors.size, 0.02)
            val roundedPlainly = errors.count { abs(it) <= 0.5 && it.roundToLong() == 0L }
            assertTrue("$bits-bit: dither changes what plain rounding gives", roundedPlainly < errors.size * 0.8)
        }
    }

    @Test
    fun `digital silence stays silent, and full scale is held at the encoding's ends`() {
        val quantizer = PcmQuantizer(C.ENCODING_PCM_16BIT)

        assertTrue((0 until 1_000).all { quantizer.quantize(0f) == 0 })
        assertEquals(32_767, quantizer.quantize(1f))
        assertEquals(-32_768, quantizer.quantize(-1f))
    }

    @Test
    fun `it writes each encoding's bytes, lowest first`() {
        val samples = floatArrayOf(-1f, 0.5f, 1f / 8_388_608)
        val expected =
            mapOf(
                C.ENCODING_PCM_16BIT to listOf(0x00, 0x80, 0x00, 0x40),
                C.ENCODING_PCM_24BIT to listOf(0x00, 0x00, 0x80, 0x00, 0x00, 0x40, 0x01, 0x00, 0x00),
                C.ENCODING_PCM_32BIT to listOf(0, 0, 0, 0x80, 0, 0, 0, 0x40, 0, 1, 0, 0),
            )
        for ((encoding, bytes) in expected) {
            val count = if (encoding == C.ENCODING_PCM_16BIT) 2 else 3
            val floats = ByteBuffer.allocate(count * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until count) floats.putFloat(samples[i])
            floats.flip()
            val out = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)

            PcmQuantizer(encoding).write(floats, out)

            assertEquals("$encoding", bytes, (0 until out.position()).map { out.get(it).toInt() and 0xFF })
        }
    }
}
