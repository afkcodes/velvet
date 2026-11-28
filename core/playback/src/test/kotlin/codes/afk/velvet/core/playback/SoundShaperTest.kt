package codes.afk.velvet.core.playback

import kotlin.math.PI
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Night mode and dialogue boost on made-up sound: tones and bursts, in mono, stereo, 5.1 and 7.1, at 44.1 and 48 kHz.
 * Levels are read once the shaping has settled (after its 50 ms ramp, the compressor's attack and its release).
 */
class SoundShaperTest {
    private fun forEveryLayout(check: (channels: Int, rate: Int) -> Unit) = layouts.forEach { (channels, rate) ->
        check(channels, rate)
    }

    // --- night mode -------------------------------------------------------------------------------------------------

    @Test
    fun `night mode brings a loud passage down by several decibels`() = forEveryLayout { channels, rate ->
        val burst = Signal.tone(1_000.0, db = -3.0, seconds = 1.5, channels, rate)

        val out = shaped(burst, night = true, boost = false)

        val peak = out.peakDb(1.0, 1.5)
        assertTrue("$channels ch at $rate: $peak dBFS", peak <= -3.0 - 6.0)
    }

    @Test
    fun `night mode leaves a quiet line about as loud, or louder`() = forEveryLayout { channels, rate ->
        val quiet = Signal.tone(1_000.0, db = -30.0, seconds = 1.5, channels, rate)

        val out = shaped(quiet, night = true, boost = false)

        val gained = out.peakDb(1.0, 1.5) + 30.0
        assertTrue("$channels ch at $rate: $gained dB", gained >= -0.5 && gained <= NightCompressor.MAKEUP_DB + 0.5)
    }

    @Test
    fun `night mode narrows the distance between quiet and loud`() {
        val quiet = shaped(Signal.tone(1_000.0, -30.0, 1.5, 2, 48_000), night = true, boost = false)
        val loud = shaped(Signal.tone(1_000.0, -3.0, 1.5, 2, 48_000), night = true, boost = false)

        val range = loud.peakDb(1.0, 1.5) - quiet.peakDb(1.0, 1.5)

        // 27 dB apart going in; the compressor's 4:1 above -24 dBFS leaves well under half of it.
        assertTrue("$range dB", range < 13.0)
    }

    @Test
    fun `the compressor's curve takes nothing under the knee and a quarter of the rise above it`() {
        assertEquals(0f, NightCompressor.reductionFor(-30f), 0f)
        assertEquals(-15.75f, NightCompressor.reductionFor(-3f), 1e-4f)
        // In the knee the curve bends from one to the other: a little at the threshold, none at its foot.
        assertEquals(0f, NightCompressor.reductionFor(-27f), 1e-6f)
        val atThreshold = NightCompressor.reductionFor(-24f)
        assertTrue(atThreshold < 0f && atThreshold > -1f)
    }

    // --- no clipping ------------------------------------------------------------------------------------------------

    @Test
    fun `with both on, nothing goes past -1 dBFS, however loud it comes in`() = forEveryLayout { channels, rate ->
        // Silence, then a full-scale burst with no warning: the hardest case for a compressor with makeup gain.
        val input = Signal.tone(80.0, db = 0.0, seconds = 1.0, channels, rate)
        input.samples.fill(0f, 0, input.frameOf(0.3) * channels)

        val out = shaped(input, night = true, boost = true)

        val peak = out.samples.maxOf { abs(it) }
        assertTrue("$channels ch at $rate: $peak", peak <= SoundShaper.CEILING + 1e-5f)
    }

    @Test
    fun `dialogue boost turned on over a full-scale centre never clips, and holds -1 dBFS once it is in`() {
        val input = Signal.tone(1_000.0, db = 0.0, seconds = 1.0, channels = 6, rate = 48_000)

        val out = shaped(input, night = false, boost = true)

        // While it comes in the ceiling comes down with it, from full scale to -1 dBFS over the 50 ms ramp.
        assertTrue(out.samples.maxOf { abs(it) } <= 1f)
        assertTrue(out.peakDb(0.06, 1.0) <= Signal.dbOf(SoundShaper.CEILING + 1e-5))
    }

    // --- off --------------------------------------------------------------------------------------------------------

    @Test
    fun `off, every sample passes through untouched, only later by the look-ahead`() =
        forEveryLayout { channels, rate ->
            val input = Signal.tone(997.0, db = -1.0, seconds = 0.5, channels, rate)

            val out = shaped(input, night = false, boost = false)

            val delay = SoundShaper.framesIn(SoundShaper.LOOKAHEAD_S, rate) * channels
            for (i in delay until input.samples.size) {
                assertEquals(input.samples[i - delay].toRawBits(), out.samples[i].toRawBits())
            }
        }

    @Test
    fun `turned off, the sound is bit for bit what came in once the ramp and the limiter have let go`() =
        forEveryLayout { channels, rate ->
            val input = Signal.tone(997.0, db = -1.0, seconds = 3.0, channels, rate)

            val out = shaped(input) { at -> (at < 1.0) to (at < 1.0) }

            val delay = SoundShaper.framesIn(SoundShaper.LOOKAHEAD_S, rate) * channels
            for (i in input.frameOf(2.0) * channels until input.samples.size) {
                assertEquals(input.samples[i - delay].toRawBits(), out.samples[i].toRawBits())
            }
        }

    // --- no clicks --------------------------------------------------------------------------------------------------

    @Test
    fun `turning either on or off mid-film never jumps from one sample to the next`() =
        forEveryLayout { channels, rate ->
            val hz = 440.0
            val input = Signal.tone(hz, db = -12.0, seconds = 2.0, channels, rate)
            val schedule = { at: Double -> (at in 0.3..1.2) to (at in 0.6..1.5) }

            val out = shaped(input, switches = schedule)

            // A sine's samples move at most its angular step times its height; a click would be far more than that.
            val peak = out.samples.maxOf { abs(it) }
            val bound = (2 * PI * hz / rate * peak).toFloat() * 1.05f + 1e-4f
            val jump = largestStep(out)
            assertTrue("$channels ch at $rate: $jump against $bound", jump <= bound)
        }

    private fun largestStep(signal: Signal): Float {
        var largest = 0f
        for (frame in 1 until signal.frames) {
            for (c in 0 until signal.channels) {
                val step =
                    abs(signal.samples[frame * signal.channels + c] - signal.samples[(frame - 1) * signal.channels + c])
                if (step > largest) largest = step
            }
        }
        return largest
    }

    // --- dialogue boost ---------------------------------------------------------------------------------------------

    @Test
    fun `with a centre channel the centre is raised 6 dB against the rest, in 5_1 and 7_1`() {
        for (channels in listOf(6, 8)) {
            for (rate in listOf(44_100, 48_000)) {
                val input = Signal.tone(1_000.0, db = -30.0, seconds = 0.5, channels, rate)

                val out = shaped(input, night = false, boost = true)

                val centre = out.rmsDb(0.2, 0.5, channel = DialogueBoost.CENTRE)
                val left = out.rmsDb(0.2, 0.5, channel = 0)
                val surround = out.rmsDb(0.2, 0.5, channel = channels - 1)
                assertEquals(6.0, centre - left, 0.05)
                assertEquals(6.0, centre - surround, 0.05)
                // About as loud as a whole: the centre up 3 dB, the rest down 3.
                assertEquals(3.0, centre - input.rmsDb(0.2, 0.5, channel = DialogueBoost.CENTRE), 0.05)
            }
        }
    }

    @Test
    fun `in stereo the voice band of the middle is raised 6 dB against the sides`() {
        for (rate in listOf(44_100, 48_000)) {
            val middle = Signal.tone(1_000.0, db = -30.0, seconds = 0.5, channels = 2, rate)
            val sides = Signal.tone(1_000.0, db = -30.0, seconds = 0.5, channels = 2, rate) { if (it == 0) 1f else -1f }

            val middleOut = shaped(middle, night = false, boost = true).rmsDb(0.2, 0.5)
            val sidesOut = shaped(sides, night = false, boost = true).rmsDb(0.2, 0.5)

            assertEquals(6.0, middleOut - sidesOut, 0.5)
        }
    }

    @Test
    fun `in stereo what is far from the voice band is not raised`() {
        val bass = Signal.tone(50.0, db = -30.0, seconds = 0.5, channels = 2, rate = 48_000)

        val out = shaped(bass, night = false, boost = true)

        // Down with the rest, 3 dB, give or take what of the band's skirt reaches 50 Hz.
        assertEquals(-3.0, out.rmsDb(0.2, 0.5) - bass.rmsDb(0.2, 0.5), 0.5)
    }

    @Test
    fun `in mono the voice band is lifted gently`() {
        for (rate in listOf(44_100, 48_000)) {
            val voice = Signal.tone(1_000.0, db = -30.0, seconds = 0.5, channels = 1, rate)
            val bass = Signal.tone(50.0, db = -30.0, seconds = 0.5, channels = 1, rate)

            val voiceGain = shaped(voice, night = false, boost = true).rmsDb(0.2, 0.5) - voice.rmsDb(0.2, 0.5)
            val bassGain = shaped(bass, night = false, boost = true).rmsDb(0.2, 0.5) - bass.rmsDb(0.2, 0.5)

            assertEquals(DialogueBoost.MONO_RELATIVE_DB.toDouble(), voiceGain - bassGain, 0.5)
            assertTrue(voiceGain > 0.0 && voiceGain < DialogueBoost.MONO_RELATIVE_DB)
        }
    }

    @Test
    fun `the shaping is always as late as its look-ahead, about 4 ms`() {
        assertEquals(192, SoundShaper(48_000, 2).latencyFrames)
        assertEquals(176, SoundShaper(44_100, 2).latencyFrames)
    }
}
