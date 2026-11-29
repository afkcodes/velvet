package codes.afk.velvet.core.playback

import android.media.AudioFormat
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.google.common.collect.Multimap
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAudioTrack
import org.robolectric.util.ReflectionHelpers

/**
 * The route decoded sound leaves on, through Velvet's stage and Media3's sink down to the AudioTrack: multichannel in
 * the encoding a direct route takes (Robolectric's AudioTrack says which, as the audio policy would), float otherwise,
 * and integers exact when nothing was done to the sound.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class OutputRouteTest {
    private val context = RuntimeEnvironment.getApplication()
    private val tuning = PlaybackTuning()
    private val mix = MixDown()
    private val routes = SoundRoutes()
    private val writes = ArrayList<TrackWrite>()
    private val listener = ShadowAudioTrack.OnAudioDataWrittenListener { _, bytes, format ->
        writes += TrackWrite(format, bytes)
    }
    private val rate = 48_000
    private val ramp = rampFrames(rate)

    @Before fun listen() = ShadowAudioTrack.addAudioDataListener(listener)

    @After
    fun stop() {
        ShadowAudioTrack.removeAudioDataListener(listener)
        ShadowAudioTrack.clearDirectPlaybackSupportedFormats()
    }

    private fun stage(routes: SoundRoutes = this.routes) =
        ShapingSink(mediaSink(context, routes = routes), tuning, mix, RecordingLogger(), routes)

    // The output's direct route takes [encoding] in [mask] at 48 kHz, as an HDMI receiver's profile says. Robolectric
    // 4.18's addDirectPlaybackSupport refuses PCM (it was written for passthrough), but the native check it backs reads
    // the same table for any encoding: the entry goes in as that method puts one in.
    private fun direct(encoding: Int, mask: Int = AudioFormat.CHANNEL_OUT_5POINT1) {
        val attributes = PlaybackAudio.attributes.platformAudioAttributes
        val format =
            ReflectionHelpers.callConstructor(
                Class.forName("org.robolectric.shadows.ShadowAudioTrack\$AudioFormatInfo"),
                *ints(encoding, rate, mask, 0),
            )
        val takes =
            ReflectionHelpers.callConstructor(
                Class.forName("org.robolectric.shadows.ShadowAudioTrack\$AudioAttributesInfo"),
                *ints(attributes.contentType, attributes.usage, attributes.flags),
            )
        ReflectionHelpers.getStaticField<Multimap<Any, Any>>(ShadowAudioTrack::class.java, "directSupportedFormats")
            .put(format, takes)
    }

    private fun ints(vararg values: Int) =
        values.map { ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType, it) }.toTypedArray()

    private fun encodings() = writes.map { it.format.encoding }.toSet()

    @Test
    fun `5_1 goes out as float when the output takes float directly`() {
        direct(AudioFormat.ENCODING_PCM_FLOAT)
        direct(AudioFormat.ENCODING_PCM_16BIT)

        stage().playSignal(Signal.tone(997.0, db = -3.0, seconds = 0.2, channels = 6, rate))

        assertEquals(setOf(AudioFormat.ENCODING_PCM_FLOAT), encodings())
        assertEquals(PcmRoute(C.ENCODING_PCM_FLOAT, PcmRoute.Why.DIRECT), routes.opened)
    }

    @Test
    fun `5_1 goes out as 16 bits when only 16 bits are direct, and a 16-bit source reaches it bit for bit`() {
        direct(AudioFormat.ENCODING_PCM_16BIT)
        val input = Signal.tone(997.0, db = 0.0, seconds = 0.5, channels = 6, rate).onGrid(16)

        stage().playSignal(input, encoding = C.ENCODING_PCM_16BIT)

        assertEquals(setOf(AudioFormat.ENCODING_PCM_16BIT), encodings())
        assertTrue(writes.all { it.format.channelMask == AudioFormat.CHANNEL_OUT_5POINT1 })
        assertEquals(PcmRoute(C.ENCODING_PCM_16BIT, PcmRoute.Why.DIRECT), routes.opened)
        val out = writes.ints()
        assertEquals(input.samples.size, out.size)
        for (i in ramp * 6 until out.size) assertEquals("at $i", (input.samples[i] * 32_768).roundToInt(), out[i])
    }

    @Test
    fun `a 24-bit source reaches a 32-bit direct route bit for bit, and a 24-bit one where only that is direct`() {
        val input = Signal.tone(997.0, db = 0.0, seconds = 0.5, channels = 8, rate).onGrid(24)
        val surround = AudioFormat.CHANNEL_OUT_7POINT1_SURROUND
        for ((encoding, shift) in
            listOf(AudioFormat.ENCODING_PCM_32BIT to 8, AudioFormat.ENCODING_PCM_24BIT_PACKED to 0)) {
            writes.clear()
            ShadowAudioTrack.clearDirectPlaybackSupportedFormats()
            direct(encoding, surround)
            direct(AudioFormat.ENCODING_PCM_16BIT, surround)

            stage().playSignal(input, encoding = C.ENCODING_PCM_24BIT)

            assertEquals("$encoding", setOf(encoding), encodings())
            val out = writes.ints()
            assertEquals("$encoding", input.samples.size, out.size)
            for (i in ramp * 8 until out.size) {
                assertEquals("$encoding at $i", (input.samples[i] * 8_388_608).roundToInt() shl shift, out[i])
            }
        }
    }

    @Test
    fun `multichannel goes out as float when no direct route takes it, the mixer's`() {
        stage().playSignal(Signal.tone(997.0, db = -3.0, seconds = 0.2, channels = 6, rate))

        assertEquals(setOf(AudioFormat.ENCODING_PCM_FLOAT), encodings())
        assertEquals(PcmRoute(C.ENCODING_PCM_FLOAT, PcmRoute.Why.MIXER), routes.opened)
    }

    @Test
    fun `stereo is always float, and so is 5_1 mixed to stereo, even where 16 bits are direct`() {
        direct(AudioFormat.ENCODING_PCM_16BIT, AudioFormat.CHANNEL_OUT_STEREO)
        direct(AudioFormat.ENCODING_PCM_16BIT)

        stage().playSignal(Signal.tone(997.0, db = -3.0, seconds = 0.2, channels = 2, rate), C.ENCODING_PCM_16BIT)
        mix.channels = Downmix.STEREO
        stage().playSignal(Signal.tone(997.0, db = -3.0, seconds = 0.2, channels = 6, rate), C.ENCODING_PCM_16BIT)

        assertEquals(setOf(AudioFormat.ENCODING_PCM_FLOAT), encodings())
        assertEquals(PcmRoute(C.ENCODING_PCM_FLOAT, PcmRoute.Why.FEW_CHANNELS), routes.opened)
    }

    @Test
    fun `7_1 folded into 5_1 takes the route 5_1 has`() {
        direct(AudioFormat.ENCODING_PCM_16BIT)
        mix.channels = Downmix.FIVE_ONE

        stage().playSignal(Signal.tone(997.0, db = -3.0, seconds = 0.2, channels = 8, rate))

        assertEquals(setOf(AudioFormat.ENCODING_PCM_16BIT), encodings())
        assertTrue(writes.all { it.format.channelMask == AudioFormat.CHANNEL_OUT_5POINT1 })
    }

    @Test
    @Config(sdk = [28])
    fun `before Android 10 multichannel goes out as 16 bits, as before, and stereo as float`() {
        stage().playSignal(Signal.tone(997.0, db = -3.0, seconds = 0.2, channels = 6, rate))
        assertEquals(PcmRoute(C.ENCODING_PCM_16BIT, PcmRoute.Why.UNASKED), routes.opened)
        assertEquals(setOf(AudioFormat.ENCODING_PCM_16BIT), encodings())

        writes.clear()
        stage().playSignal(Signal.tone(997.0, db = -3.0, seconds = 0.2, channels = 2, rate))
        assertEquals(setOf(AudioFormat.ENCODING_PCM_FLOAT), encodings())
    }

    @Test
    fun `dither comes only when something was done to the sound, and stays within a bit and a half`() {
        val input = Signal.tone(997.0, db = -6.0, seconds = 1.0, channels = 6, rate).onGrid(16)
        tuning.nightMode = true

        // The same sound, the same night mode, on a route that takes float: what was quantized, before it was.
        stage().playSignal(input, encoding = C.ENCODING_PCM_16BIT)
        val shaped = writes.samples()
        writes.clear()
        direct(AudioFormat.ENCODING_PCM_16BIT)
        stage().playSignal(input, encoding = C.ENCODING_PCM_16BIT)
        val out = writes.ints()

        val errors = (ramp * 6 until out.size).map { out[it] - shaped[it].toDouble() * 32_768 }
        assertTrue(errors.all { abs(it) < 1.5 })
        assertEquals(0.0, errors.average(), 0.05)
        // Plain rounding would put every error within half a bit; dither spreads them, as triangular noise does.
        assertTrue(errors.count { abs(it) > 0.5 } > errors.size / 10)
    }

    @Test
    fun `when a direct route appears mid-film, the old route plays out to its last frame and the new one opens`() {
        var takes = emptySet<Int>()
        val routes = SoundRoutes({ encoding, _, _ -> encoding in takes }, sdk = 35)
        val receiver = OutputFacts(deviceChannels = 6, spatialized = false, television = true)
        var nowMs = 0L
        val chooser = OutputChooser({ _, _ -> receiver }, routes, tuning)
        val sink = MixFollowingSink(stage(routes), mix, chooser, RecordingLogger(), { nowMs })
        val input = Signal.tone(997.0, db = -3.0, seconds = 2.0, channels = 6, rate).onGrid(16)

        sink.playSignal(input, encoding = C.ENCODING_PCM_16BIT) { timeUs ->
            nowMs = timeUs / 1_000
            // The receiver's HDMI takes 16-bit 5.1 directly from a second on.
            if (timeUs >= 1_000_000) takes = setOf(C.ENCODING_PCM_16BIT)
        }

        val floats = writes.filter { it.format.encoding == AudioFormat.ENCODING_PCM_FLOAT }
        val shorts = writes.filter { it.format.encoding == AudioFormat.ENCODING_PCM_16BIT }
        assertEquals(input.frames, floats.frames() + shorts.frames())
        assertTrue(floats.frames() > rate && shorts.frames() > rate / 2)
        assertEquals(writes.indexOfLast { it in floats } + 1, writes.indexOfFirst { it in shorts })
        val out = shorts.ints()
        val first = floats.frames() * 6
        for (i in ramp * 6 until out.size) assertEquals(
            "at $i",
            (input.samples[first + i] * 32_768).roundToInt(),
            out[i],
        )
    }
}
