package codes.afk.velvet.core.playback

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Velvet's mixes inside the shaping chain, to stereo and 7.1 into 5.1: never a clipped sample, and exactly the mix when
 * nothing is loud.
 */
class MixShapingTest {
    private val h = Downmix.MINUS_3_DB
    private val rates = listOf(44_100, 48_000)

    // A float's last bit of rounding over the ceiling, about -140 dB: no sample is ever really over -1 dBFS.
    private val ceiling = SoundShaper.CEILING + 1e-7f

    /**
     * Silence, then [signal] in [channel] only (every channel when null), with no warning: the limiter's worst case.
     */
    private fun burst(channels: Int, rate: Int, channel: Int?, signal: (Int) -> Float): Signal {
        val samples = FloatArray(rate * channels)
        for (frame in rate * 3 / 10 until rate) {
            for (c in 0 until channels) if (channel == null || c == channel)
                samples[frame * channels + c] = signal(frame)
        }
        return Signal(samples, channels, rate)
    }

    @Test
    fun `full scale in any channel of 5_1 or 7_1, or in all at once, never comes out over -1 dBFS`() {
        for (channels in listOf(6, 8)) {
            for (rate in rates) {
                val tone = Signal.tone(1_000.0, db = 0.0, seconds = 1.0, channels = 1, rate).samples
                val signals = listOf("tone" to { frame: Int -> tone[frame] }, "step" to { _: Int -> 1f })
                for (channel in (0 until channels).map<Int, Int?> { it } + null) {
                    for ((name, signal) in signals) {
                        val out = mixedDown(burst(channels, rate, channel, signal))

                        val peak = out.samples.maxOf { abs(it) }
                        assertTrue("$channels ch at $rate, channel $channel, $name: $peak", peak <= ceiling)
                    }
                }
            }
        }
    }

    @Test
    fun `with night mode and dialogue boost on too, full scale everywhere never comes out over -1 dBFS`() {
        for (channels in listOf(6, 8)) {
            for (rate in rates) {
                val out = mixedDown(burst(channels, rate, channel = null) { 1f }, night = true, boost = true)

                assertTrue("$channels ch at $rate", out.samples.maxOf { abs(it) } <= ceiling)
            }
        }
    }

    @Test
    fun `a quiet 5_1 or 7_1 comes out exactly as the ITU mix, as late as the look-ahead, the limiter idle`() {
        for (channels in listOf(6, 8)) {
            for (rate in rates) {
                // A tone at a different level in every channel, well under -1 dBFS even summed.
                val input = Signal.tone(997.0, db = -20.0, seconds = 0.5, channels, rate) { 1f - it * .05f }

                val out = mixedDown(input)

                val delay = SoundShaper.framesIn(SoundShaper.LOOKAHEAD_S, rate)
                for (frame in delay until input.frames) {
                    val x = { c: Int -> input.samples[(frame - delay) * channels + c] }
                    var left = x(0) + h * x(2) + h * x(4)
                    var right = x(1) + h * x(2) + h * x(5)
                    if (channels == 8) {
                        left += h * x(6)
                        right += h * x(7)
                    }
                    assertEquals(left.toRawBits(), out.samples[frame * 2].toRawBits())
                    assertEquals(right.toRawBits(), out.samples[frame * 2 + 1].toRawBits())
                }
            }
        }
    }

    @Test
    fun `dialogue boost lifts the centre on the whole layout, before the mix down`() {
        val centre =
            Signal.tone(1_000.0, db = -30.0, seconds = 0.5, channels = 6, rate = 48_000) {
                if (it == DialogueBoost.CENTRE) 1f else 0f
            }
        val left =
            Signal.tone(1_000.0, db = -30.0, seconds = 0.5, channels = 6, rate = 48_000) {
                if (it == 0) 1f else 0f
            }

        val centreGain = mixedDown(centre, boost = true).rmsDb(0.2, 0.5) - mixedDown(centre).rmsDb(0.2, 0.5)
        val leftGain = mixedDown(left, boost = true).rmsDb(0.2, 0.5) - mixedDown(left).rmsDb(0.2, 0.5)

        // The centre up 3 dB and the rest down 3, as in 5.1 itself: after the mix the centre couldn't be told apart.
        assertEquals(DialogueBoost.RELATIVE_DB / 2.0, centreGain, 0.05)
        assertEquals(-DialogueBoost.RELATIVE_DB / 2.0, leftGain, 0.05)
    }

    @Test
    fun `a mix comes out in its channels, as late as the shaping always is`() {
        val stereo = SoundShaper(48_000, 8, Downmix.stereo(8))
        val fiveOne = SoundShaper(48_000, 8, Downmix.fiveOne(8))

        assertEquals(2, stereo.outputChannels)
        assertEquals(6, fiveOne.outputChannels)
        assertEquals(8, SoundShaper(48_000, 8).outputChannels)
        assertEquals(SoundShaper(48_000, 8).latencyFrames, stereo.latencyFrames)
        assertEquals(SoundShaper(48_000, 8).latencyFrames, fiveOne.latencyFrames)
    }

    // --- 7.1 into 5.1 -----------------------------------------------------------------------------------------------

    @Test
    fun `7_1 folded into 5_1 under full scale in any channel, or in all at once, never comes out over -1 dBFS`() {
        for (rate in rates) {
            val tone = Signal.tone(1_000.0, db = 0.0, seconds = 1.0, channels = 1, rate).samples
            val signals = listOf("tone" to { frame: Int -> tone[frame] }, "step" to { _: Int -> 1f })
            for (channel in (0 until 8).map<Int, Int?> { it } + null) {
                for ((name, signal) in signals) {
                    val out = folded(burst(8, rate, channel, signal))

                    val peak = out.samples.maxOf { abs(it) }
                    assertTrue("at $rate, channel $channel, $name: $peak", peak <= ceiling)
                }
            }
            // And with night mode and dialogue boost on.
            val loud = folded(burst(8, rate, channel = null) { 1f }, night = true, boost = true)
            assertTrue("at $rate, both on", loud.samples.maxOf { abs(it) } <= ceiling)
        }
    }

    @Test
    fun `a quiet 7_1 folds into 5_1 exactly, front, centre and LFE as they are, as late as the look-ahead`() {
        for (rate in rates) {
            val input = Signal.tone(997.0, db = -20.0, seconds = 0.5, channels = 8, rate) { 1f - it * .05f }

            val out = folded(input)

            val delay = SoundShaper.framesIn(SoundShaper.LOOKAHEAD_S, rate)
            for (frame in delay until input.frames) {
                val x = { c: Int -> input.samples[(frame - delay) * 8 + c] }
                val y = { c: Int -> out.samples[frame * 6 + c] }
                for (c in 0 until 4) assertEquals(x(c).toRawBits(), y(c).toRawBits())
                assertEquals((h * x(4) + h * x(6)).toRawBits(), y(4).toRawBits())
                assertEquals((h * x(5) + h * x(7)).toRawBits(), y(5).toRawBits())
            }
        }
    }

    @Test
    fun `full scale in a side and its back, where Android's fold would clip, comes out at -1 dBFS`() {
        // The same full-scale step in the left back and left side: Android adds them at 1.0 each, 2.0, +6 dBFS.
        val input = burst(8, 48_000, channel = null) { 1f }
        for (frame in 0 until input.frames) for (c in listOf(0, 1, 2, 3, 5, 7)) input.samples[frame * 8 + c] = 0f

        val out = folded(input)

        assertEquals(Signal.dbOf(SoundShaper.CEILING.toDouble()), out.peakDb(0.35, 1.0, channel = 4), 0.01)
    }
}
