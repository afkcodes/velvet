package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.test.utils.FakeDataSource
import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.model.Subtitle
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
    private val parts = EngineParts()
    private val collector = DiagnosticsCollector(parts = parts)
    private val eventTime = EventTime(0, Timeline.EMPTY, 0, null, 0, Timeline.EMPTY, 0, null, 0, 0)
    private val mode = DisplayModeInfo(3, 3840, 2160, 23.976f)
    private val display = DisplayDiagnostics(mode, setOf(HdrFormat.HDR10))

    private val video =
        Format.Builder()
            .setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
            .setCodecs("dvhe.08.06")
            .setWidth(3840)
            .setHeight(2160)
            .setFrameRate(23.976f)
            .setContainerMimeType(MimeTypes.VIDEO_MATROSKA)
            .build()
    private val audio =
        Format.Builder()
            .setId("2")
            .setSampleMimeType(MimeTypes.AUDIO_E_AC3_JOC)
            .setChannelCount(6)
            .setSampleRate(48_000)
            .setLanguage("en")
            .setLabel("Atmos 5.1")
            .build()

    private val network = FakeDataSource()
    private val spec = DataSpec(Uri.parse("https://cdn.example.net/film.mkv"))

    private fun snapshot(readings: EngineReadings = EngineReadings(12_000, display)) = collector.snapshot(readings)

    private fun audioTrack(encoding: Int) = AudioSink.AudioTrackConfig(encoding, 48_000, 252, false, false, 0)

    @Test
    fun `before anything happens there is nothing to show but the buffer and display`() {
        val result = snapshot()
        assertNull(result.video)
        assertNull(result.audio)
        assertNull(result.subtitles)
        assertNull(result.network.currentBps)
        assertNull(result.network.averageBps)
        assertNull(result.network.startupMs)
        assertNull(result.source.tracks)
        assertEquals(12_000L, result.network.bufferedMs)
        assertEquals(display, result.display)
    }

    @Test
    fun `video format and decoder come together, with how long the decoder took to start`() {
        collector.video.onVideoInputFormatChanged(eventTime, video, null)
        collector.video.onVideoDecoderInitialized(eventTime, "c2.amlogic.hevc.decoder", 0, 38)
        val result = snapshot().video!!
        assertEquals("8", result.dolbyVisionProfile)
        assertEquals("c2.amlogic.hevc.decoder", result.decoderName)
        assertEquals(38L, result.decoder?.initMs)
        assertEquals(HdrFormat.DOLBY_VISION, result.hdr)
        assertEquals(6, result.details.dolbyVisionLevel)
        assertEquals("Matroska", snapshot().source.container)
    }

    @Test
    fun `a bitstream audio track is passthrough and has no decoder`() {
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        collector.audio.onAudioTrackInitialized(eventTime, audioTrack(C.ENCODING_E_AC3_JOC))
        val result = snapshot().audio!!
        assertTrue(result.isPassthrough)
        assertEquals("E-AC-3 JOC", result.outputEncoding)
        assertNull(result.decoderName)
        assertEquals(AudioOutputDetails(48_000, 6, offload = false, tunneling = false), result.output)
    }

    @Test
    fun `a decoded audio track shows its decoder, and the track says what it is`() {
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        collector.audio.onAudioDecoderInitialized(eventTime, "c2.android.eac3.decoder", 0, 0)
        collector.audio.onAudioTrackInitialized(eventTime, audioTrack(C.ENCODING_PCM_16BIT))
        val result = snapshot().audio!!
        assertFalse(result.isPassthrough)
        assertEquals("c2.android.eac3.decoder", result.decoderName)
        assertEquals("English", result.track?.language)
        assertEquals("Atmos 5.1", result.track?.title)
        assertEquals("Dolby Digital Plus", result.track?.codecName)
        assertTrue(result.track!!.atmos)
    }

    @Test
    fun `decoded surround on a stereo device reaches it as stereo, as the device said when the output opened`() {
        var device: OutputDevice? = OutputDevice(AudioDevice.BLUETOOTH, 2)
        val collector = DiagnosticsCollector(outputDevice = { device })
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        collector.audio.onAudioDecoderInitialized(eventTime, "ffmpegLavc60.31.102-eac3", 0, 0)
        collector.audio.onAudioTrackInitialized(eventTime, audioTrack(C.ENCODING_PCM_16BIT))
        device = OutputDevice(AudioDevice.HDMI, 8)

        val result = collector.snapshot(EngineReadings(12_000, display)).audio!!
        assertEquals(2, result.outputChannels)
        assertEquals(AudioDevice.BLUETOOTH, result.device)
        assertTrue(result.isFfmpeg)
    }

    @Test
    fun `decoded sound's output says the encoding its route opened the AudioTrack in, a bitstream its own`() {
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        parts.routes.opened = PcmRoute(C.ENCODING_PCM_16BIT, PcmRoute.Why.DIRECT)

        // Media3's sink reports the float it writes; the output quantized it for a direct 16-bit route.
        collector.audio.onAudioTrackInitialized(eventTime, audioTrack(C.ENCODING_PCM_FLOAT))
        assertEquals("PCM 16-bit", snapshot().audio!!.outputEncoding)

        parts.routes.opened = null
        collector.audio.onAudioTrackInitialized(eventTime, audioTrack(C.ENCODING_E_AC3_JOC))
        assertEquals("E-AC-3 JOC", snapshot().audio!!.outputEncoding)
    }

    @Test
    fun `underruns add up, and a new audio track keeps counting them`() {
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        repeat(2) { collector.audio.onAudioUnderrun(eventTime, 0, 0, 0) }
        collector.audio.onAudioDisabled(eventTime, DecoderCounters())
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        collector.audio.onAudioUnderrun(eventTime, 0, 0, 0)

        assertEquals(3, snapshot().audio?.underruns)
    }

    @Test
    fun `the frames are the decoder's own counts`() {
        collector.video.onVideoInputFormatChanged(eventTime, video, null)
        val counters =
            DecoderCounters().apply {
                renderedOutputBufferCount = 41_232
                droppedBufferCount = 7
                skippedOutputBufferCount = 2
                maxConsecutiveDroppedBufferCount = 4
            }

        val frames = snapshot(EngineReadings(0, display, videoCounters = counters)).video?.frames
        assertEquals(FrameCounts(rendered = 41_232, dropped = 7, skipped = 2, mostDroppedInARow = 4), frames)
    }

    @Test
    fun `bandwidth reports the average of the player's loads since the start`() {
        collector.bandwidth.onBandwidthEstimate(eventTime, 1_000, 10_000_000, 80_000_000)
        collector.bandwidth.onBandwidthEstimate(eventTime, 1_000, 5_000_000, 60_000_000)
        val result = snapshot().network
        assertEquals(60_000_000L, result.averageBps) // 15 MB in 2 s = 60 Mbit/s
    }

    @Test
    fun `now is what came from the network over the last seconds, over every connection, and how many there are`() {
        // The player's own estimate sees only its loads; most bytes come through the read-ahead's connections.
        collector.bandwidth.onBandwidthEstimate(eventTime, 1_000, 200_000, 1_700_000)
        fun at(seconds: Long, megabytes: Long) =
            snapshot(EngineReadings(12_000, display, nowMs = seconds * 1_000)).also {
                parts.downloads.onBytesTransferred(network, spec, true, (megabytes * 1_000_000).toInt())
            }
        parts.readAhead.downloading(connections = 3)

        assertNull(at(seconds = 10, megabytes = 1).network.currentBps)
        at(seconds = 11, megabytes = 1)
        assertEquals(8_000_000L, at(seconds = 12, megabytes = 0).network.currentBps)
        repeat(6) { at(seconds = 13L + it, megabytes = 0) }
        val quiet = at(seconds = 19, megabytes = 0).network

        assertNull(quiet.currentBps)
        assertEquals(3, quiet.connections)
    }

    @Test
    fun `a stream on a tailnet host gives its host as tailnet, never by its name`() {
        collector.reset(PlaybackRequest("https://box.fake-tailnet.ts.net/stream/film.mkv?token=fake", "Dune"))

        assertEquals("tailnet", snapshot().source.host)
    }

    @Test
    fun `the network says while parallel downloading still measures its host, and not once it has learned it`() {
        val probing = Connections.probing(ConnectionProbe(trialMs = 1_000)) { 0 }
        parts.readAhead.follows(probing)
        assertTrue(snapshot().network.measuringConnections)

        probing.limit()
        assertFalse(snapshot().network.measuringConnections)

        val stopped = Connections.probing(ConnectionProbe(trialMs = 1_000)) { 0 }
        parts.readAhead.follows(stopped)
        parts.readAhead.stopped(stopped)
        assertFalse(snapshot().network.measuringConnections)
        parts.readAhead.follows(Connections.fixed(4))
        assertFalse(snapshot().network.measuringConnections)
    }

    @Test
    fun `an unknown bandwidth estimate is not reported`() {
        collector.bandwidth.onBandwidthEstimate(eventTime, 0, 0, -1)
        assertNull(snapshot().network.currentBps)
        assertNull(snapshot().network.averageBps)
    }

    @Test
    fun `the tracks are counted, and the audio and subtitles shown are placed among them`() {
        val english = Format.Builder().setId("sub-en").setSampleMimeType(MimeTypes.APPLICATION_SUBRIP).build()
        val french = english.buildUpon().setId("4").setLanguage("fr").build()
        collector.reset(PlaybackRequest("https://cdn.example.net/x.mkv", "Dune", subtitles = listOf(addOnSubtitle())))
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        val tracks =
            Tracks(
                listOf(
                    group(video, selected = true),
                    group(audio.buildUpon().setId("1").build(), selected = false),
                    group(audio, selected = true),
                    group(french, selected = false),
                    group(english, selected = true),
                )
            )

        val result = snapshot(EngineReadings(0, display, tracks = tracks))

        assertEquals(TrackCounts(video = 1, audio = 2, subtitles = 2), result.source.tracks)
        assertEquals(TrackPlace(2, 2), result.audio?.track?.place)
        assertEquals(TrackPlace(2, 2), result.subtitles?.place)
        assertTrue(result.subtitles!!.external)
        assertEquals("cdn.example.net", result.source.host)
    }

    @Test
    fun `a converted stream counts its frames and failed RPUs`() {
        collector.video.onVideoInputFormatChanged(
            eventTime,
            Profile7Conversion.asProfile81(profile7(), "libdovi 3.4"),
            null,
        )
        repeat(3) { parts.conversion.count(RpuOutcome.CONVERTED) }
        parts.conversion.count(RpuOutcome.FAILED)

        val conversion = snapshot().video?.dolbyVisionConversion
        assertEquals(4L, conversion?.framesConverted)
        assertEquals(1L, conversion?.rpusFailed)
    }

    @Test
    fun `the measured bitrate is the meter's of the track playing`() {
        collector.audio.onAudioInputFormatChanged(eventTime, audio, null)
        val meter = parts.tracks.register(C.TRACK_TYPE_AUDIO).also { it.format = audio }
        for (second in 0L..3L) meter.add(second * 1_000_000, 80_000)

        assertEquals(640_000L, snapshot().audio?.bitrate?.measured?.recentBps)
    }

    @Test
    fun `a released decoder and disabled renderers clear what was shown`() {
        collector.video.onVideoInputFormatChanged(eventTime, video, null)
        collector.video.onVideoDecoderInitialized(eventTime, "dec", 0, 0)
        collector.video.onVideoDecoderReleased(eventTime, "dec")
        assertNull(snapshot().video!!.decoderName)
        assertNull(snapshot().video!!.decoder)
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
        collector.audio.onAudioUnderrun(eventTime, 0, 0, 0)
        collector.bandwidth.onBandwidthEstimate(eventTime, 1_000, 1_000, 8_000)
        parts.conversion.count(RpuOutcome.CONVERTED)
        parts.tracks.register(C.TRACK_TYPE_AUDIO).format = audio
        collector.reset()
        val result = snapshot()
        assertNull(result.video)
        assertNull(result.audio)
        assertNull(result.network.currentBps)
        assertNull(result.source.host)
        assertEquals(0L, parts.conversion.framesConverted)
        assertNull(parts.tracks.of(audio, C.TRACK_TYPE_AUDIO))
    }

    private fun group(format: Format, selected: Boolean) =
        Tracks.Group(TrackGroup(format), false, intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(selected))

    private fun addOnSubtitle() = Subtitle(id = "sub-en", url = "https://subs.example.net/en.srt", language = "eng")

    private fun profile7() =
        Format.Builder().setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION).setCodecs("dvhe.07.06").build()
}
