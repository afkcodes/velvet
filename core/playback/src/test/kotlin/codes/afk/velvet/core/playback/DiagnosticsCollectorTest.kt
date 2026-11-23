package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime
import androidx.media3.exoplayer.audio.AudioSink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class DiagnosticsCollectorTest {
    private val collector = DiagnosticsCollector()
    private val eventTime = EventTime(0, Timeline.EMPTY, 0, null, 0, Timeline.EMPTY, 0, null, 0, 0)
    private val mode = DisplayModeInfo(3, 3840, 2160, 23.976f)

    private val video =
        Format.Builder()
            .setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
            .setCodecs("dvhe.08.06")
            .setWidth(3840)
            .setHeight(2160)
            .setFrameRate(23.976f)
            .build()
    private val audio =
        Format.Builder().setSampleMimeType(MimeTypes.AUDIO_E_AC3_JOC).setChannelCount(6).setSampleRate(48_000).build()

    private fun snapshot() = collector.snapshot(bufferedDurationMs = 12_000, displayMode = mode)

    private fun audioTrack(encoding: Int) = AudioSink.AudioTrackConfig(encoding, 48_000, 252, false, false, 0)

    @Test
    fun `before anything happens there is nothing to show but the buffer and display`() {
        val result = snapshot()
        assertNull(result.video)
        assertNull(result.audio)
        assertNull(result.currentBitrateBps)
        assertNull(result.averageBitrateBps)
        assertEquals(12_000, result.bufferedDurationMs)
        assertEquals(0, result.droppedFrames)
        assertEquals(mode, result.displayMode)
    }

    @Test
    fun `video format and decoder come together`() {
        collector.video.onVideoInputFormatChanged(eventTime, video, null)
        collector.video.onVideoDecoderInitialized(eventTime, "c2.amlogic.hevc.decoder", 0, 0)
        val result = snapshot().video!!
        assertEquals("8", result.dolbyVisionProfile)
        assertEquals("c2.amlogic.hevc.decoder", result.decoderName)
        assertEquals(HdrFormat.DOLBY_VISION, result.hdr)
    }

    @Test
    fun `a bitstream audio track is passthrough and has no decoder`() {
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        collector.audio.onAudioTrackInitialized(eventTime, audioTrack(C.ENCODING_E_AC3_JOC))
        val result = snapshot().audio!!
        assertTrue(result.isPassthrough)
        assertEquals("E-AC-3 JOC", result.outputEncoding)
        assertNull(result.decoderName)
    }

    @Test
    fun `a decoded audio track shows its decoder`() {
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        collector.audio.onAudioDecoderInitialized(eventTime, "c2.android.eac3.decoder", 0, 0)
        collector.audio.onAudioTrackInitialized(eventTime, audioTrack(C.ENCODING_PCM_16BIT))
        val result = snapshot().audio!!
        assertFalse(result.isPassthrough)
        assertEquals("c2.android.eac3.decoder", result.decoderName)
    }

    @Test
    fun `decoded surround on a stereo device reaches it as stereo, as the device said when the output opened`() {
        var device: Int? = 2
        val collector = DiagnosticsCollector { device }
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        collector.audio.onAudioDecoderInitialized(eventTime, "ffmpegLavc60.31.102-eac3", 0, 0)
        collector.audio.onAudioTrackInitialized(eventTime, audioTrack(C.ENCODING_PCM_16BIT))
        device = 8

        val result = collector.snapshot(bufferedDurationMs = 12_000, displayMode = mode).audio!!
        assertEquals(2, result.outputChannels)
        assertTrue(result.isFfmpeg)
    }

    @Test
    fun `dropped frames add up`() {
        collector.video.onDroppedVideoFrames(eventTime, 3, 1_000)
        collector.video.onDroppedVideoFrames(eventTime, 4, 1_000)
        assertEquals(7, snapshot().droppedFrames)
    }

    @Test
    fun `bandwidth reports the latest estimate and the average since the start`() {
        collector.bandwidth.onBandwidthEstimate(eventTime, 1_000, 10_000_000, 80_000_000)
        collector.bandwidth.onBandwidthEstimate(eventTime, 1_000, 5_000_000, 60_000_000)
        val result = snapshot()
        assertEquals(60_000_000L, result.currentBitrateBps)
        assertEquals(60_000_000L, result.averageBitrateBps) // 15 MB in 2 s = 60 Mbit/s
    }

    @Test
    fun `an unknown bandwidth estimate is not reported`() {
        collector.bandwidth.onBandwidthEstimate(eventTime, 0, 0, -1)
        assertNull(snapshot().currentBitrateBps)
        assertNull(snapshot().averageBitrateBps)
    }

    @Test
    fun `a released decoder and disabled renderers clear what was shown`() {
        collector.video.onVideoInputFormatChanged(eventTime, video, null)
        collector.video.onVideoDecoderInitialized(eventTime, "dec", 0, 0)
        collector.video.onVideoDecoderReleased(eventTime, "dec")
        assertNull(snapshot().video!!.decoderName)
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        collector.audio.onAudioTrackInitialized(eventTime, audioTrack(C.ENCODING_AC3))
        collector.audio.onAudioDecoderInitialized(eventTime, "adec", 0, 0)
        collector.audio.onAudioDecoderReleased(eventTime, "adec")
        assertNull(snapshot().audio!!.decoderName)
    }

    @Test
    fun `reset forgets everything from the previous media`() {
        collector.video.onVideoInputFormatChanged(eventTime, video, null)
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        collector.audio.onAudioTrackInitialized(eventTime, audioTrack(C.ENCODING_AC3))
        collector.video.onDroppedVideoFrames(eventTime, 5, 1_000)
        collector.bandwidth.onBandwidthEstimate(eventTime, 1_000, 1_000, 8_000)
        collector.reset()
        val result = snapshot()
        assertNull(result.video)
        assertNull(result.audio)
        assertEquals(0, result.droppedFrames)
        assertNull(result.currentBitrateBps)
    }
}
