package codes.afk.velvet.core.playback

import android.media.AudioFormat
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowAudioTrack

/**
 * A decoder that changes its output mid-stream, as a TV's Dolby decoder does when it mixes 5.1 down to stereo itself as
 * it starts: Media3's renderer configures the sink again with the decoder's new format, the stream going on, and
 * Velvet's sound path (the mix decision, the stage, Media3's sink, down to the AudioTrack) follows it. The old format
 * plays out to its last frame, then the new one plays, each sample as the decoder gave it, and the log says what the
 * decoder gives each time.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class DecoderFormatChangeTest {
    private val context = RuntimeEnvironment.getApplication()
    private val mix = MixDown()
    private val logger = RecordingLogger()
    private val writes = ArrayList<TrackWrite>()
    private val listener = ShadowAudioTrack.OnAudioDataWrittenListener { _, bytes, format ->
        writes += TrackWrite(format, bytes)
    }

    @Before fun listen() = ShadowAudioTrack.addAudioDataListener(listener)

    @After fun stopListening() = ShadowAudioTrack.removeAudioDataListener(listener)

    private val rate = 48_000

    // The sink as the app builds it, on a TV whose output doesn't say what it takes (Velvet leaves its layouts alone)
    // or
    // a phone's stereo speakers (Velvet mixes 5.1 down), the output full after 8 KiB a write as a real one fills.
    private fun soundPath(output: OutputFacts): AudioSink {
        val stage =
            ShapingSink(mediaSink(context, fullAfterBytes = 8_192), PlaybackTuning(), mix, logger, SoundRoutes())
        return MixFollowingSink(stage, mix, OutputChooser({ _, _ -> output }, SoundRoutes()), logger)
    }

    private val tv = OutputFacts(deviceChannels = null, spatialized = false, television = true)
    private val phone = OutputFacts(deviceChannels = 2, spatialized = false, television = false)

    private val surround = Signal.tone(997.0, db = -3.0, seconds = 0.5, channels = 6, rate)
    private val stereo = Signal.tone(440.0, db = -3.0, seconds = 0.5, channels = 2, rate).onGrid(16)

    @Test
    fun `6 ch float then 2 ch 16-bit mid-stream, the 5_1 plays out to its last frame, then the stereo, exact`() {
        val sink = soundPath(tv)

        sink.playChange(surround, C.ENCODING_PCM_FLOAT, stereo, C.ENCODING_PCM_16BIT)

        assertPlayedInTurn(surround, stereo)
        assertEquals(
            listOf(
                "decoded sound comes as float, 6 ch at 48000 Hz",
                "decoded sound comes as 16-bit, 2 ch at 48000 Hz",
            ),
            decoderLines(),
        )
        assertEquals(1_000_000L, sink.getCurrentPositionUs(true))
    }

    @Test
    fun `2 ch 16-bit then 6 ch float mid-stream, the stereo plays out to its last frame, then the 5_1, exact`() {
        val sink = soundPath(tv)

        sink.playChange(stereo, C.ENCODING_PCM_16BIT, surround, C.ENCODING_PCM_FLOAT)

        assertPlayedInTurn(stereo, surround)
        assertEquals(
            listOf(
                "decoded sound comes as 16-bit, 2 ch at 48000 Hz",
                "decoded sound comes as float, 6 ch at 48000 Hz",
            ),
            decoderLines(),
        )
        assertEquals(1_000_000L, sink.getCurrentPositionUs(true))
    }

    @Test
    fun `on a phone the 5_1 Velvet mixed to stereo and the decoder's own stereo follow each other, every frame`() {
        for ((first, second) in listOf(surround to stereo, stereo to surround)) {
            writes.clear()
            val sink = soundPath(phone)
            val firstEncoding = if (first.channels == 6) C.ENCODING_PCM_FLOAT else C.ENCODING_PCM_16BIT
            val secondEncoding = if (second.channels == 6) C.ENCODING_PCM_FLOAT else C.ENCODING_PCM_16BIT

            sink.playChange(first, firstEncoding, second, secondEncoding)

            assertTrue(writes.all { it.channels == 2 && it.format.encoding == AudioFormat.ENCODING_PCM_FLOAT })
            assertEquals(first.frames + second.frames, writes.frames())
            assertTrue(writes.samples().maxOf { abs(it) } <= SoundShaper.CEILING + 1e-6f)
            assertEquals(1_000_000L, sink.getCurrentPositionUs(true))
        }
    }

    // Plays [first] as [firstEncoding] from the start, then [second] as [secondEncoding] from where [first] ends,
    // configured again between them as Media3's renderer does for a decoder's new output format, and ends the stream.
    private fun AudioSink.playChange(first: Signal, firstEncoding: Int, second: Signal, secondEncoding: Int) {
        playSignal(first, firstEncoding, end = false)
        playSignal(second, secondEncoding, startUs = 500_000)
    }

    // Everything of [first] reached the AudioTrack in its own layout before anything of [second], then all of
    // [second], each sample as the decoder gave it (after Media3's ramp when an output opens).
    private fun assertPlayedInTurn(first: Signal, second: Signal) {
        val firstWrites = writes.filter { it.channels == first.channels }
        val secondWrites = writes.filter { it.channels == second.channels }
        assertTrue(writes.all { it.format.encoding == AudioFormat.ENCODING_PCM_FLOAT })
        assertEquals(
            writes.indexOfLast { it.channels == first.channels } + 1,
            writes.indexOfFirst {
                it.channels == second.channels
            },
        )
        assertEquals(first.frames, firstWrites.frames())
        assertEquals(second.frames, secondWrites.frames())
        assertExact(first, firstWrites.samples())
        assertExact(second, secondWrites.samples())
    }

    private fun assertExact(input: Signal, out: FloatArray) {
        for (i in rampFrames(rate) * input.channels until input.samples.size) {
            assertEquals("${input.channels} ch at $i", input.samples[i].toRawBits(), out[i].toRawBits())
        }
    }

    // What the stage said the decoder gives, each time it was configured.
    private fun decoderLines(): List<String> =
        logger.lines
            .filter { "decoded sound comes as" in it }
            .map { it.substringAfter(": ").substringBefore(", and goes out") }
}
