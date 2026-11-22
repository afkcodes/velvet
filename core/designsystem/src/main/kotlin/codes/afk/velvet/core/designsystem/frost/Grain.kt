package codes.afk.velvet.core.designsystem.frost

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import java.nio.ByteBuffer
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The room's grain (`.grain` in the Home mock, Uta's "tooth"): an SVG `feTurbulence`, fractal noise, base frequency
 * 1.15, two octaves, stitched, 160 dp square, whose alpha is taken times .06 and painted white, so the dark of the room
 * does not band. It is the algorithm the SVG specification publishes, so it is the mock's noise at this screen's own
 * pixels. Baked once, off the main thread (about 190 KB at the POCO's density); [tile] keeps the one in use.
 */
internal object Grain {
    @Volatile private var baked: Pair<Float, Bitmap>? = null

    /** The tile for [density] if it is baked already, else null. Light. */
    fun baked(density: Float): Bitmap? = baked?.takeIf { it.first == density }?.second

    /** The tile for [density], as an alpha-only bitmap. Heavy the first time: call it off the main thread. */
    fun tile(density: Float): Bitmap {
        baked?.let { (forDensity, bitmap) -> if (forDensity == density) return bitmap }
        val edge = (Frost.GRAIN_TILE_DP * density).roundToInt().coerceAtLeast(1)
        val bitmap = createBitmap(edge, edge, Bitmap.Config.ALPHA_8)
        bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(alphas(edge, density)))
        bitmap.prepareToDraw()
        baked = density to bitmap
        return bitmap
    }

    /** The tile's alpha bytes: [edge] square, at [density] pixels to the mock's px. Pure. */
    fun alphas(edge: Int, density: Float): ByteArray {
        val noise = Turbulence()
        val out = ByteArray(edge * edge)
        for (y in 0 until edge) {
            for (x in 0 until edge) {
                val value = noise.fractalAlpha(x / density, y / density)
                out[y * edge + x] = (value.coerceIn(0f, 1f) * Frost.GRAIN_ALPHA * MAX_BYTE).roundToInt().toByte()
            }
        }
        return out
    }

    private const val MAX_BYTE = 255f

    /**
     * `feTurbulence`'s reference code, for the alpha channel only, which is all the mock's colour matrix keeps. Seed 0,
     * stitching on: the tile joins itself.
     */
    private class Turbulence {
        private val lattice = IntArray(LATTICE_SIZE + LATTICE_SIZE + 2)
        private val gradient = Array(LATTICE_SIZE + LATTICE_SIZE + 2) { FloatArray(2) }

        init {
            var seed = setupSeed(0)
            // The four channels draw their gradients in turn; only the last is kept, but the draws for the others
            // must still be made to reach it.
            repeat(CHANNELS) {
                for (i in 0 until LATTICE_SIZE) {
                    lattice[i] = i
                    seed = random(seed)
                    var gx = ((seed % (LATTICE_SIZE + LATTICE_SIZE)) - LATTICE_SIZE).toFloat() / LATTICE_SIZE
                    seed = random(seed)
                    var gy = ((seed % (LATTICE_SIZE + LATTICE_SIZE)) - LATTICE_SIZE).toFloat() / LATTICE_SIZE
                    val length = sqrt(gx * gx + gy * gy)
                    gx /= length
                    gy /= length
                    gradient[i][0] = gx
                    gradient[i][1] = gy
                }
            }
            var i = LATTICE_SIZE - 1
            while (i > 0) {
                val k = lattice[i]
                seed = random(seed)
                val j = seed % LATTICE_SIZE
                lattice[i] = lattice[j]
                lattice[j] = k
                i--
            }
            for (n in 0 until LATTICE_SIZE + 2) {
                lattice[LATTICE_SIZE + n] = lattice[n]
                gradient[LATTICE_SIZE + n][0] = gradient[n][0]
                gradient[LATTICE_SIZE + n][1] = gradient[n][1]
            }
        }

        /** `(turbulence + 1) / 2`, as a filter's fractal noise maps to a channel. */
        fun fractalAlpha(x: Float, y: Float): Float {
            var sum = 0f
            var vx = x * Frost.GRAIN_FREQUENCY
            var vy = y * Frost.GRAIN_FREQUENCY
            var ratio = 1f
            var wrapX = TILE_LATTICE + PERLIN_OFFSET
            var wrapY = TILE_LATTICE + PERLIN_OFFSET
            var width = TILE_LATTICE
            repeat(Frost.GRAIN_OCTAVES) {
                sum += noise2(vx, vy, width, wrapX, wrapY) / ratio
                vx *= 2f
                vy *= 2f
                ratio *= 2f
                width *= 2
                wrapX = 2 * wrapX - PERLIN_OFFSET
                wrapY = 2 * wrapY - PERLIN_OFFSET
            }
            return (sum + 1f) / 2f
        }

        @Suppress("CyclomaticComplexMethod") // the specification's reference code, kept as it reads there
        private fun noise2(vx: Float, vy: Float, width: Int, wrapX: Int, wrapY: Int): Float {
            val tx = vx + PERLIN_OFFSET
            val ty = vy + PERLIN_OFFSET
            var bx0 = floor(tx).toInt()
            var by0 = floor(ty).toInt()
            var bx1 = bx0 + 1
            var by1 = by0 + 1
            val rx0 = tx - floor(tx)
            val ry0 = ty - floor(ty)
            val rx1 = rx0 - 1f
            val ry1 = ry0 - 1f
            if (bx0 >= wrapX) bx0 -= width
            if (bx1 >= wrapX) bx1 -= width
            if (by0 >= wrapY) by0 -= width
            if (by1 >= wrapY) by1 -= width
            bx0 = bx0 and LATTICE_MASK
            bx1 = bx1 and LATTICE_MASK
            by0 = by0 and LATTICE_MASK
            by1 = by1 and LATTICE_MASK
            val i = lattice[bx0]
            val j = lattice[bx1]
            val b00 = lattice[i + by0]
            val b10 = lattice[j + by0]
            val b01 = lattice[i + by1]
            val b11 = lattice[j + by1]
            val sx = curve(rx0)
            val sy = curve(ry0)
            val a = mix(sx, dot(b00, rx0, ry0), dot(b10, rx1, ry0))
            val b = mix(sx, dot(b01, rx0, ry1), dot(b11, rx1, ry1))
            return mix(sy, a, b)
        }

        private fun dot(index: Int, x: Float, y: Float): Float = x * gradient[index][0] + y * gradient[index][1]

        @Suppress("MagicNumber") // the specification's smoothstep, 3t² - 2t³, kept as it reads there
        private fun curve(t: Float): Float = t * t * (3f - 2f * t)

        private fun mix(t: Float, a: Float, b: Float): Float = a + t * (b - a)

        private fun setupSeed(seed: Int): Int {
            var s = seed
            if (s <= 0) s = -(s % (RAND_M - 1)) + 1
            if (s > RAND_M - 1) s = RAND_M - 1
            return s
        }

        private fun random(seed: Int): Int {
            var result = RAND_A * (seed % RAND_Q) - RAND_R * (seed / RAND_Q)
            if (result <= 0) result += RAND_M
            return result
        }

        private companion object {
            const val RAND_M = 2147483647
            const val RAND_A = 16807
            const val RAND_Q = 127773
            const val RAND_R = 2836
            const val LATTICE_SIZE = 0x100
            const val LATTICE_MASK = 0xFF
            const val PERLIN_OFFSET = 4096
            const val CHANNELS = 4

            /** How many lattice cells the 160 px tile holds at the base frequency: 184 exactly, so it stitches. */
            const val TILE_LATTICE = 184
        }
    }
}
