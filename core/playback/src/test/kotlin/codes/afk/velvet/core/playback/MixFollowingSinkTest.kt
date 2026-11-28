package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Velvet's decision to mix down, taken for each configuration and kept true to the output while the film plays. */
@OptIn(UnstableApi::class)
class MixFollowingSinkTest {
    private val speaker = OutputFacts(deviceChannels = 2, spatialized = false, television = false)
    private val usb71Headset = OutputFacts(deviceChannels = 8, spatialized = false, television = false)
    private val spatialHeadphones = OutputFacts(deviceChannels = 2, spatialized = true, television = false)
    private val receiver51 = OutputFacts(deviceChannels = 6, spatialized = false, television = true)

    private var facts = speaker
    private var reads = 0
    private var nowMs = 0L
    private val configured = mutableListOf<AudioSink.AudioSinkConfig>()
    private var handles = true
    private var refuseNext = false
    private val mix = MixDown()
    private val logger = RecordingLogger()

    // The sink underneath: it keeps what it was configured with, and takes or refuses buffers as told.
    private val inner =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AudioSink::class.java)) { _, method, args ->
            when (method.name) {
                "configure" -> {
                    if (refuseNext) {
                        refuseNext = false
                        throw AudioSink.ConfigurationException("refused", Format.Builder().build())
                    }
                    configured += args[0] as AudioSink.AudioSinkConfig
                    null
                }
                "handleBuffer" -> handles
                else -> null
            }
        } as AudioSink

    private val sink =
        MixFollowingSink(
            inner,
            mix,
            { _, _ ->
                reads++
                facts
            },
            logger,
            { nowMs },
        )

    private fun pcm(channels: Int) =
        AudioSink.AudioSinkConfig.Builder(
                Format.Builder()
                    .setSampleMimeType(MimeTypes.AUDIO_RAW)
                    .setPcmEncoding(C.ENCODING_PCM_16BIT)
                    .setChannelCount(channels)
                    .setSampleRate(48_000)
                    .build()
            )
            .build()

    private val atmos =
        AudioSink.AudioSinkConfig.Builder(
                Format.Builder()
                    .setSampleMimeType(MimeTypes.AUDIO_E_AC3_JOC)
                    .setChannelCount(8)
                    .setSampleRate(48_000)
                    .build()
            )
            .build()

    private fun buffer(atMs: Long): Boolean {
        nowMs = atMs
        return sink.handleBuffer(ByteBuffer.allocate(0), atMs * 1_000, 1)
    }

    @Test
    fun `5_1 on a stereo output is mixed down by Velvet, on a 7_1 headset or with spatial audio it is not`() {
        sink.configure(pcm(6))
        assertTrue(mix.active)

        facts = usb71Headset
        sink.configure(pcm(6))
        assertFalse(mix.active)

        facts = spatialHeadphones
        sink.configure(pcm(6))
        assertFalse(mix.active)
    }

    @Test
    fun `7_1 on a 5_1 output is folded into 5_1 by Velvet, 5_1 on it is left as it is`() {
        facts = receiver51

        sink.configure(pcm(8))
        assertEquals(Downmix.FIVE_ONE, mix.channels)

        sink.configure(pcm(6))
        assertEquals(null, mix.channels)
    }

    @Test
    fun `7_1 playing when the output changes from stereo to a 5_1 receiver is folded instead of mixed`() {
        sink.configure(pcm(8))
        assertEquals(Downmix.STEREO, mix.channels)

        facts = receiver51
        buffer(atMs = 1_000)

        assertEquals(listOf(pcm(8), pcm(8)), configured)
        assertEquals(Downmix.FIVE_ONE, mix.channels)
    }

    @Test
    fun `a bitstream and a Dolby stream the device decodes itself are never mixed down`() {
        sink.configure(atmos)
        assertFalse(mix.active)

        mix.configuringDeviceDolby = true
        sink.configure(pcm(8))
        assertFalse(mix.active)
    }

    @Test
    fun `when the output changes mid-film, the sink is configured again with the same format`() {
        sink.configure(pcm(6))
        facts = usb71Headset

        buffer(atMs = 500)
        assertEquals(1, configured.size)
        assertTrue(mix.active)

        // Looked at again a second after it last was.
        buffer(atMs = 1_000)
        assertEquals(listOf(pcm(6), pcm(6)), configured)
        assertFalse(mix.active)

        facts = speaker
        buffer(atMs = 2_000)
        assertEquals(3, configured.size)
        assertTrue(mix.active)
    }

    @Test
    fun `while the decision holds, the sink is never configured again`() {
        sink.configure(pcm(8))

        for (second in 1..10) buffer(atMs = second * 1_000L)

        assertEquals(1, configured.size)
        assertTrue(mix.active)
    }

    @Test
    fun `stereo, a bitstream and the device's Dolby decoding never ask the system again while they play`() {
        sink.configure(pcm(2))
        for (second in 1..5) buffer(atMs = second * 1_000L)
        sink.configure(atmos)
        for (second in 6..10) buffer(atMs = second * 1_000L)
        mix.configuringDeviceDolby = true
        sink.configure(pcm(6))
        mix.configuringDeviceDolby = false
        for (second in 11..15) buffer(atMs = second * 1_000L)

        // Once at each configuration, and never between.
        assertEquals(3, reads)
    }

    @Test
    fun `a buffer handed in part is finished before the sink takes a new configuration`() {
        sink.configure(pcm(6))
        handles = false
        buffer(atMs = 500)
        facts = usb71Headset

        // The rest of the buffer, past the second: it goes in as the sink was configured.
        handles = true
        buffer(atMs = 1_500)
        assertEquals(1, configured.size)

        buffer(atMs = 1_600)
        assertEquals(2, configured.size)
        assertFalse(mix.active)
    }

    @Test
    fun `an output that can't take the new layout plays on as it was configured`() {
        sink.configure(pcm(6))
        facts = usb71Headset
        refuseNext = true

        buffer(atMs = 1_000)

        assertTrue(mix.active)
        assertEquals(listOf(pcm(6), pcm(6)), configured)
        assertTrue(
            logger.lines
                .single()
                .startsWith("MixDown: the output refused the sound's own channels, so it plays on as it was")
        )
    }
}
