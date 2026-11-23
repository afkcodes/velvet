package codes.afk.velvet.core.designsystem.motion

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import kotlin.math.PI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uta's springs, at Uta's numbers, and Compose running the curve Uta's design solves. */
class FeelTest {
    private val all =
        listOf(
            Feels.Nav,
            Feels.Fade,
            Feels.Snap,
            Feels.Bounce,
            Feels.Press,
            Feels.Soft,
            Feels.BackOut,
            Feels.BackReturn,
        )

    @Test
    fun `the springs are Uta's`() {
        assertEquals(Feel(.44f, 1f), Feels.Nav)
        assertEquals(Feel(.3f, 1f), Feels.Fade)
        assertEquals(Feel(.36f, .78f), Feels.Snap)
        assertEquals(Feel(.42f, .66f), Feels.Bounce)
        assertEquals(Feel(.32f, .58f), Feels.Press)
        assertEquals(Feel(.62f, 1f), Feels.Soft)
        assertEquals(Feel(.38f, 1f), Feels.BackOut)
        assertEquals(Feel(.36f, 1f), Feels.BackReturn)
    }

    @Test
    fun `stiffness is the square of 2 pi over the response`() {
        val w = 2.0 * PI / .44
        assertEquals((w * w).toFloat(), Feels.Nav.stiffness, 1e-2f)
    }

    /** What makes this a port and not a resemblance: Compose's own simulation lands on the design's `x(t)`. */
    @Test
    fun `a Compose spring runs the design's curve`() {
        val from = AnimationVector1D(0f)
        val to = AnimationVector1D(1f)
        val still = AnimationVector1D(0f)
        all.forEach { feel ->
            val compose = feel.spec<Float>().vectorize(Float.VectorConverter)
            for (ms in 0..MAX_MS step STEP_MS) {
                val value = compose.getValueFromNanos(ms * NANOS_PER_MS, from, to, still).value
                assertEquals("$feel at $ms ms", feel.at(ms / 1000f), value, 2e-3f)
            }
        }
    }

    @Test
    fun `a critically damped spring never passes its rest, and an underdamped one does`() {
        fun peak(feel: Feel) = (0..2000).maxOf { feel.at(it / 1000f) }
        assertTrue(peak(Feels.Nav) <= 1f)
        assertTrue(peak(Feels.Soft) <= 1f)
        assertTrue(peak(Feels.Press) > 1.05f)
        assertTrue(peak(Feels.Bounce) > 1.02f)
        assertTrue(peak(Feels.Snap) > 1f)
    }

    @Test
    fun `the rate is the slope of the curve`() {
        val t = .1f
        val h = 1e-3f
        val slope = (Feels.Nav.at(t + h) - Feels.Nav.at(t - h)) / (2 * h)
        assertEquals(slope, Feels.Nav.rateAt(t), 1e-1f)
    }

    @Test
    fun `a spring settles when it stays within its rest`() {
        val settle = Feels.Nav.settleSeconds
        assertTrue("Nav settles in about half a second: $settle", settle in .4f..1f)
        assertEquals(1f, Feels.Nav.at(settle), .0012f)
    }

    @Test
    fun `a finger's speed is handed on over what is left, floored and capped as Uta does`() {
        assertEquals(.5f * 1000f / 200f, Feels.handedVelocity(.5f, 200f), 1e-4f)
        // Under 60 dp left, the distance counts as 60.
        assertEquals(.5f * 1000f / 60f, Feels.handedVelocity(.5f, 10f), 1e-4f)
        assertEquals(Feel.MAX_HANDED_VELOCITY, Feels.handedVelocity(5f, 100f), 0f)
    }

    private companion object {
        const val MAX_MS = 800
        const val STEP_MS = 16
        const val NANOS_PER_MS = 1_000_000L
    }
}
