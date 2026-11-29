package codes.afk.velvet.core.playback

import android.media.AudioFormat
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.AudioSink
import com.google.common.primitives.ImmutableIntArray
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowAudioTrack

/**
 * Velvet's stage in front of Media3's sink, driving the real sink (float output on, as the app builds it) down to the
 * AudioTrack: what reaches the AudioTrack, sample by sample, and where the sink says the film is while it plays.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class ShapingSinkTest {
    private val context = RuntimeEnvironment.getApplication()
    private val tuning = PlaybackTuning()
    private val mix = MixDown()
    private val writes = ArrayList<TrackWrite>()
    private val listener = ShadowAudioTrack.OnAudioDataWrittenListener { _, bytes, format ->
        writes += TrackWrite(format, bytes)
    }

    @Before fun listen() = ShadowAudioTrack.addAudioDataListener(listener)

    @After fun stopListening() = ShadowAudioTrack.removeAudioDataListener(listener)

    private fun stage(fullAfterBytes: Int = Int.MAX_VALUE) =
        ShapingSink(mediaSink(context, fullAfterBytes), tuning, mix, RecordingLogger(), SoundRoutes())

    private val rate = 48_000
    private val ceiling = SoundShaper.CEILING + 1e-6f

    // --- float from the decoder to the AudioTrack -------------------------------------------------------------------

    @Test
    fun `16-, 24- and 32-bit and float all reach the AudioTrack as float, every sample exact, none lost or late`() {
        val encodings =
            listOf(
                C.ENCODING_PCM_16BIT to 16,
                C.ENCODING_PCM_24BIT to 24,
                C.ENCODING_PCM_32BIT to 24,
                C.ENCODING_PCM_FLOAT to 24,
            )
        for ((encoding, bits) in encodings) {
            writes.clear()
            val input = Signal.tone(997.0, db = 0.0, seconds = 0.5, channels = 2, rate).onGrid(bits)
            // Each encoding's most negative sample: -1 exactly, the decoder's own, after Media3's 20 ms ramp.
            input.samples[rampFrames(rate) * 2 + 10] = -1f

            stage().playSignal(input, encoding)

            assertTrue("$encoding", writes.all { it.format.encoding == AudioFormat.ENCODING_PCM_FLOAT })
            assertTrue("$encoding", writes.all { it.format.channelMask == AudioFormat.CHANNEL_OUT_STEREO })
            val out = writes.samples()
            assertEquals("$encoding", input.samples.size, out.size)
            for (i in rampFrames(rate) * 2 until input.samples.size) {
                assertEquals("$encoding at $i", input.samples[i].toRawBits(), out[i].toRawBits())
            }
        }
    }

    @Test
    fun `off, the AudioTrack gets what a Media3 sink without the stage gives it, bit for bit, also after a seek`() {
        val first = Signal.tone(997.0, db = -0.1, seconds = 0.3, channels = 6, rate)
        val second = Signal.tone(440.0, db = -0.1, seconds = 0.3, channels = 6, rate)

        val (plainBefore, plainAfter) = seekThrough(mediaSink(context), first, second)
        val (stageBefore, stageAfter) = seekThrough(stage(), first, second)

        // Media3's own 20 ms ramp after each flush included: nothing silent, late or changed of the stage's. Before the
        // seek the stage still held its look-ahead, which the seek drops with what the output had not played.
        val lookahead = SoundShaper.framesIn(SoundShaper.LOOKAHEAD_S, rate) * 6
        assertEquals(plainBefore.size - lookahead, stageBefore.size)
        for (i in stageBefore.indices) assertEquals("at $i", plainBefore[i].toRawBits(), stageBefore[i].toRawBits())
        assertEquals(plainAfter.size, stageAfter.size)
        for (i in plainAfter.indices) assertEquals("at $i", plainAfter[i].toRawBits(), stageAfter[i].toRawBits())
    }

    // Plays [first] into [sink], seeks, plays [second] from 10 s to its end, and gives what reached the AudioTrack
    // before the seek and after it.
    private fun seekThrough(sink: AudioSink, first: Signal, second: Signal): Pair<FloatArray, FloatArray> {
        writes.clear()
        sink.playSignal(first, end = false)
        val before = writes.samples()
        writes.clear()
        sink.flush()
        sink.playSignal(second, startUs = 10_000_000, configure = false)
        return before to writes.samples()
    }

    @Test
    fun `an overshoot of +0_84 dBFS comes out at -1 dBFS, not clipped`() {
        // Sintel's AC-3 centre, decoded by FFmpeg in float.
        val input = Signal.tone(1_000.0, db = 0.84, seconds = 1.0, channels = 6, rate)

        stage().playSignal(input)

        val out = writes.samples()
        assertEquals(input.samples.size, out.size)
        assertEquals(SoundShaper.CEILING, out.drop(rampFrames(rate) * 6).maxOf { abs(it) }, 1e-6f)
    }

    // --- time -------------------------------------------------------------------------------------------------------

    @Test
    fun `the position is the film's time of the frame playing, as a sink without the stage says it`() {
        for (startUs in listOf(0L, 10_000_000L)) {
            val input = Signal.tone(997.0, db = -6.0, seconds = 1.0, channels = 6, rate)
            for (sink in listOf(mediaSink(context), stage())) {
                writes.clear()
                sink.playSignal(input, startUs = startUs, chunk = 1_536, end = false) {
                    val played = writes.frames().toLong()
                    if (played > 0) {
                        val positionUs = sink.getCurrentPositionUs(false)
                        assertEquals(startUs + Util.sampleCountToDurationUs(played, rate), positionUs)
                    }
                }
                while (!sink.isEnded) sink.playToEndOfStream()

                assertEquals(input.frames, writes.frames())
                assertEquals(startUs + 1_000_000, sink.getCurrentPositionUs(true))
            }
        }
    }

    @Test
    fun `at the end of the stream every frame that went in comes out, whatever the shaping, the output full or not`() {
        val cases =
            listOf(
                Triple("off", 2, null),
                Triple("night mode and dialogue boost", 6, null),
                Triple("mixed to stereo", 6, Downmix.STEREO),
                Triple("7.1 folded into 5.1", 8, Downmix.FIVE_ONE),
            )
        for ((case, channels, target) in cases) {
            for (seconds in listOf(0.002, 0.5)) {
                for (full in listOf(Int.MAX_VALUE, 4_096)) {
                    writes.clear()
                    tuning.nightMode = case.startsWith("night")
                    tuning.dialogueBoost = case.startsWith("night")
                    mix.channels = target
                    val input = Signal.tone(997.0, db = -3.0, seconds, channels, rate)

                    stage(fullAfterBytes = full).playSignal(input)

                    assertEquals("$case, $seconds s, full at $full", input.frames, writes.frames())
                }
            }
        }
    }

    @Test
    fun `at 1_25x and 0_5x the sound is that much shorter or longer, and the position follows the film`() {
        for (speed in listOf(1.25f, 0.5f)) {
            writes.clear()
            val input = Signal.tone(997.0, db = -6.0, seconds = 2.0, channels = 2, rate)
            val sink = stage()
            sink.playbackParameters = PlaybackParameters(speed)
            var last = 0L

            sink.playSignal(input, startUs = 5_000_000, end = false) {
                val played = writes.frames()
                val positionUs = sink.getCurrentPositionUs(false)
                if (played > 0) {
                    // The film's time of what has played: as much more than the time played as the speed says.
                    val filmUs = 5_000_000 + (Util.sampleCountToDurationUs(played.toLong(), rate) * speed).toLong()
                    assertEquals("$speed: $positionUs", filmUs.toDouble(), positionUs.toDouble(), 20_000.0)
                    assertTrue(positionUs >= last)
                    last = positionUs
                }
            }
            while (!sink.isEnded) sink.playToEndOfStream()

            assertEquals(PlaybackParameters(speed), sink.playbackParameters)
            assertEquals("$speed", input.frames / speed.toDouble(), writes.frames().toDouble(), input.frames * .01)
            assertEquals("$speed", 7_000_000.0, sink.getCurrentPositionUs(true).toDouble(), 1_000.0)
            // Sonic only cross-fades the sound with itself, in float: never louder than it came.
            assertTrue("$speed", writes.samples().maxOf { abs(it) } <= input.samples.maxOf { abs(it) } + 1e-6f)
        }
    }

    @Test
    fun `a new speed mid-film applies after what was stretched at the old one, and the position ends at the end`() {
        val input = Signal.tone(997.0, db = -6.0, seconds = 2.0, channels = 2, rate)
        val sink = stage()

        sink.playSignal(input, end = false) { timeUs ->
            if (timeUs >= 1_000_000) sink.playbackParameters = PlaybackParameters(1.25f)
        }
        while (!sink.isEnded) sink.playToEndOfStream()

        // About one second at normal speed, then one at 1.25x.
        assertEquals(rate + rate / 1.25, writes.frames().toDouble(), rate * .02)
        assertEquals(2_000_000.0, sink.getCurrentPositionUs(true).toDouble(), 1_000.0)
    }

    // --- 7.1 into 5.1 -----------------------------------------------------------------------------------------------

    @Test
    fun `7_1 folded into 5_1 under full scale in every channel never comes out over -1 dBFS`() {
        mix.channels = Downmix.FIVE_ONE
        for (sign in listOf(1f, -1f)) {
            writes.clear()
            val input = Signal(FloatArray(rate * 8) { sign }, channels = 8, rate)

            stage().playSignal(input)

            assertTrue(writes.all { it.format.channelMask == AudioFormat.CHANNEL_OUT_5POINT1 })
            assertEquals(input.frames, writes.frames())
            assertTrue(writes.samples().maxOf { abs(it) } <= ceiling)
        }
    }

    // --- a bitstream ------------------------------------------------------------------------------------------------

    @Test
    fun `a bitstream passes through untouched, as the decoder hands it over`() {
        val calls = ArrayList<Pair<String, List<Any?>>>()
        val inner =
            Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AudioSink::class.java)) { _, method, args ->
                calls += method.name to (args?.toList() ?: emptyList())
                when (method.name) {
                    "handleBuffer" -> true
                    "getCurrentPositionUs" -> 123_456L
                    "getPlaybackParameters" -> PlaybackParameters.DEFAULT
                    "getFormatSupport" -> AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY
                    "supportsFormat",
                    "isEnded",
                    "hasPendingData" -> false
                    else -> null
                }
            } as AudioSink
        val sink = ShapingSink(inner, tuning, mix, RecordingLogger(), SoundRoutes())
        val truehd =
            AudioSink.AudioSinkConfig.Builder(
                    Format.Builder()
                        .setSampleMimeType(MimeTypes.AUDIO_TRUEHD)
                        .setChannelCount(8)
                        .setSampleRate(48_000)
                        .build()
                )
                .build()
        val access = ByteBuffer.wrap(ByteArray(4_000) { it.toByte() })

        sink.configure(truehd)
        sink.handleBuffer(access, 40_000, 16)
        sink.handleDiscontinuity()
        sink.playbackParameters = PlaybackParameters(1.25f)

        assertSame(truehd, calls.single { it.first == "configure" }.second[0])
        val handed = calls.single { it.first == "handleBuffer" }.second
        assertSame(access, handed[0])
        assertEquals(listOf<Any?>(40_000L, 16), handed.drop(1))
        assertEquals(4_000, access.remaining())
        assertTrue(calls.any { it.first == "handleDiscontinuity" })
        assertTrue(calls.any { it.first == "setPlaybackParameters" })
        assertEquals(123_456L, sink.getCurrentPositionUs(false))
    }

    @Test
    @Suppress("DEPRECATION") // The override Media3 deprecates but still honours, which the stage must carry.
    fun `a buffer size the renderer asks for reaches the inner sink as long in frames, without the channel mapping`() {
        val configured = ArrayList<AudioSink.AudioSinkConfig>()
        val inner =
            Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AudioSink::class.java)) { _, method, args ->
                if (method.name == "configure") configured += args[0] as AudioSink.AudioSinkConfig
                if (method.name == "getPlaybackParameters") PlaybackParameters.DEFAULT else null
            } as AudioSink
        val sink = ShapingSink(inner, tuning, mix, RecordingLogger(), SoundRoutes())
        // 16-bit 5.1, a thousand frames of it, its channels reordered as a Vorbis decoder's are.
        val pcm51 = Util.getPcmFormat(C.ENCODING_PCM_16BIT, 6, rate)

        sink.configure(
            AudioSink.AudioSinkConfig.Builder(pcm51)
                .setPreferredBufferSizeOverride(1_000 * 6 * 2)
                .setOutputChannelMapping(ImmutableIntArray.of(0, 2, 1, 5, 3, 4))
                .build()
        )
        mix.channels = Downmix.STEREO
        sink.configure(AudioSink.AudioSinkConfig.Builder(pcm51).setPreferredBufferSizeOverride(1_000 * 6 * 2).build())

        // A thousand frames of float: 5.1 as it is, then mixed to stereo; the stage applied the mapping itself.
        assertEquals(listOf(1_000 * 6 * 4, 1_000 * 2 * 4), configured.map { it.preferredBufferSizeOverride })
        assertTrue(configured.all { it.outputChannelMapping == null })
        assertEquals(listOf(6, 2), configured.map { it.format.channelCount })
        // Left unset, it stays unset.
        sink.configure(AudioSink.AudioSinkConfig.Builder(pcm51).build())
        assertEquals(0, configured.last().preferredBufferSizeOverride)
    }

    // --- configurations and jumps -----------------------------------------------------------------------------------

    @Test
    fun `when the output changes mid-film, the old layout plays out to its last frame, then the new one plays`() {
        val output = OutputFacts(deviceChannels = 2, spatialized = false, television = false)
        var facts = output
        var nowMs = 0L
        val chooser = OutputChooser({ _, _ -> facts }, SoundRoutes(), tuning)
        val sink = MixFollowingSink(stage(fullAfterBytes = 8_192), mix, chooser, RecordingLogger(), { nowMs })
        val input = Signal.tone(997.0, db = -3.0, seconds = 2.0, channels = 6, rate).onGrid(16)

        sink.playSignal(input, encoding = C.ENCODING_PCM_16BIT) { timeUs ->
            nowMs = timeUs / 1_000
            // A USB 5.1 headset plugged in after a second.
            if (timeUs >= 1_000_000) facts = output.copy(deviceChannels = 6)
        }

        val stereo = writes.filter { it.channels == 2 }
        val surround = writes.filter { it.channels == 6 }
        assertEquals(input.frames, stereo.frames() + surround.frames())
        assertTrue(stereo.frames() > rate && surround.frames() > rate / 2)
        // Everything in the stereo track comes before everything in the 5.1 one.
        assertEquals(writes.indexOfLast { it.channels == 2 } + 1, writes.indexOfFirst { it.channels == 6 })
        // And the 5.1 is the source's own samples, from the frame after the last stereo one.
        val first = stereo.frames()
        val out = surround.samples()
        for (i in rampFrames(rate) * 6 until out.size) {
            assertEquals("at $i", input.samples[first * 6 + i].toRawBits(), out[i].toRawBits())
        }
    }

    @Test
    fun `a jump in the film's time plays out what came before it, and the position follows the jump`() {
        val reported = ArrayList<String>()
        val sink = stage()
        sink.setListener(
            object : AudioSink.Listener {
                override fun onPositionDiscontinuity() {
                    reported += "discontinuity"
                }

                override fun onAudioSinkError(audioSinkError: Exception) {
                    reported += audioSinkError::class.java.simpleName
                }

                override fun onUnderrun(bufferSize: Int, bufferSizeMs: Long, elapsedSinceLastFeedMs: Long) = Unit

                override fun onSkipSilenceEnabledChanged(skipSilenceEnabled: Boolean) = Unit
            }
        )
        val input = Signal.tone(997.0, db = -6.0, seconds = 0.5, channels = 2, rate)

        sink.playSignal(input, end = false)
        // The stream goes on 10 s later in the film, unannounced.
        sink.playSignal(input, startUs = 10_000_000, configure = false)

        assertEquals(listOf("UnexpectedDiscontinuityException", "discontinuity"), reported)
        assertEquals(input.frames * 2, writes.frames())
        assertEquals(10_500_000L, sink.getCurrentPositionUs(true))
    }

    @Test
    fun `a seek drops what the stage held of the sound before it`() {
        val before = Signal.tone(997.0, db = -6.0, seconds = 0.5, channels = 2, rate)
        val after = Signal.tone(440.0, db = -6.0, seconds = 0.5, channels = 2, rate)
        val sink = stage()

        sink.playSignal(before, end = false)
        val beforeSeek = writes.frames()
        writes.clear()
        sink.flush()
        sink.playSignal(after, startUs = 30_000_000, configure = false)

        // All but the look-ahead had gone out; after the seek, exactly the new sound, from its first frame.
        assertEquals(before.frames - SoundShaper.framesIn(SoundShaper.LOOKAHEAD_S, rate), beforeSeek)
        val out = writes.samples()
        assertEquals(after.samples.size, out.size)
        for (i in rampFrames(rate) * 2 until out.size) assertEquals(after.samples[i].toRawBits(), out[i].toRawBits())
        assertEquals(30_500_000L, sink.getCurrentPositionUs(true))
        assertFalse(sink.hasPendingData())
    }
}
