package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.ConnectionSpeed
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.Transport
import codes.afk.velvet.core.playback.AudioDevice
import codes.afk.velvet.core.playback.AudioDiagnostics
import codes.afk.velvet.core.playback.AudioOutputDetails
import codes.afk.velvet.core.playback.AudioTrackDetails
import codes.afk.velvet.core.playback.DecoderDetails
import codes.afk.velvet.core.playback.DeviceDiagnostics
import codes.afk.velvet.core.playback.DisplayDiagnostics
import codes.afk.velvet.core.playback.DisplayModeInfo
import codes.afk.velvet.core.playback.Downmixer
import codes.afk.velvet.core.playback.FrameCounts
import codes.afk.velvet.core.playback.HdrFormat
import codes.afk.velvet.core.playback.HdrMastering
import codes.afk.velvet.core.playback.MeasuredBitrate
import codes.afk.velvet.core.playback.NetworkDiagnostics
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.ShownPicture
import codes.afk.velvet.core.playback.SourceDiagnostics
import codes.afk.velvet.core.playback.StorageAhead
import codes.afk.velvet.core.playback.StorageDiagnostics
import codes.afk.velvet.core.playback.SubtitleDiagnostics
import codes.afk.velvet.core.playback.TrackBitrate
import codes.afk.velvet.core.playback.TrackCounts
import codes.afk.velvet.core.playback.TrackPlace
import codes.afk.velvet.core.playback.VideoColour
import codes.afk.velvet.core.playback.VideoDetails
import codes.afk.velvet.core.playback.VideoDiagnostics
import codes.afk.velvet.core.ui.FileSize
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** How the stats word what the engine knows, row by row. */
class PlayerStatsTest {
    private val hevc =
        VideoDiagnostics(
            codec = "HEVC",
            widthPx = 3840,
            heightPx = 2160,
            frameRate = 23.976f,
            hdr = HdrFormat.HDR10,
            dolbyVisionProfile = null,
            decoderName = "c2.qti.hevc.decoder",
            details =
                VideoDetails(
                    codecString = "hvc1.2.4.L153.B0",
                    profile = "Main 10",
                    level = "5.1",
                    bitDepth = 10,
                    colour = VideoColour("BT.2020", "PQ", "Limited"),
                    mastering = HdrMastering(1000, 0, 1_412, 386),
                    pixelAspectRatio = 4f / 3f,
                ),
            decoder = DecoderDetails(hardware = true, initMs = 38),
            frames = FrameCounts(rendered = 41_232, dropped = 7, skipped = 2, mostDroppedInARow = 4),
            shown = ShownPicture(2400, 1350, PictureFit.Fill),
        )

    private val trueHd =
        AudioDiagnostics(
            codec = "TrueHD",
            channels = 8,
            sampleRateHz = 48_000,
            isPassthrough = false,
            outputEncoding = "PCM 16-bit",
            decoderName = "ffmpegLavc61.19.100-truehd",
            outputChannels = 2,
            track = AudioTrackDetails("English", "TrueHD Atmos 7.1", "Dolby TrueHD", true, 24, TrackPlace(2, 6)),
            output = AudioOutputDetails(48_000, 8, offload = false, tunneling = false),
            device = AudioDevice.BLUETOOTH,
            underruns = 2,
        )

    private fun video(video: VideoDiagnostics = hevc) = statsOf(PlaybackDiagnostics(video = video)).section("Video")

    private fun audio(audio: AudioDiagnostics = trueHd) = statsOf(PlaybackDiagnostics(audio = audio)).section("Audio")

    @Test
    fun `the picture is told in full, from its codec string to how it is drawn`() {
        val rows = video()

        assertEquals("HEVC Main 10 · Level 5.1 · hvc1.2.4.L153.B0", rows["Codec"])
        assertEquals("3840 × 2160 · PAR 1.333 · shown 2400 × 1350 (Fill)", rows["Size"])
        assertEquals("10-bit", rows["Bit depth"])
        assertEquals("BT.2020 · PQ · Limited", rows["Colour"])
        assertEquals("peak 1000 nits · black < 1 nit", rows["Mastering"])
        assertEquals("MaxCLL 1412 · MaxFALL 386", rows["Light"])
        assertEquals("c2.qti.hevc.decoder · hardware · 38 ms to start", rows["Decoder"])
        assertEquals("41,232 shown · 7 dropped (4 in a row) · 2 skipped", rows["Frames"])
    }

    @Test
    fun `a film with bars in its frame says its picture's shape, and that Fit took the bars off the screen`() {
        val scope =
            hevc.copy(
                widthPx = 1920,
                heightPx = 1080,
                details = VideoDetails(),
                pictureAspect = 2.39f,
                shown = ShownPicture(2400, 1004, PictureFit.Fit, barsRemoved = true),
            )

        assertEquals("1920 × 1080 · picture 2.39:1 · shown 2400 × 1004 (Fit, bars removed)", video(scope)["Size"])
    }

    @Test
    fun `where the screen is as wide as the picture, Fit removes nothing and the stats say only the shape`() {
        val scope =
            hevc.copy(
                widthPx = 1920,
                heightPx = 1080,
                details = VideoDetails(),
                pictureAspect = 2.386f,
                shown = ShownPicture(1920, 805, PictureFit.Fit),
            )

        assertEquals("1920 × 1080 · picture 2.39:1 · shown 1920 × 805 (Fit)", video(scope)["Size"])
    }

    @Test
    fun `a value wraps only between its parts, never inside one`() {
        val size = statsOf(PlaybackDiagnostics(video = hevc)).first().rows.first { it.label == "Size" }.value

        assertEquals("3840\u00A0×\u00A02160 · PAR\u00A01.333 · shown\u00A02400\u00A0×\u00A01350\u00A0(Fill)", size)
        assertEquals("TrueHD\u00A07.1 → FFmpeg → stereo", partsKeptWhole("TrueHD 7.1 → FFmpeg → stereo"))
        assertEquals("142\u00A0Mb\u2060/\u2060s · 4\u00A0GB", partsKeptWhole("142 Mb/s · 4 GB"))
    }

    @Test
    fun `the mastering light says its peak and black in nits, a black under one nit as such`() {
        fun mastering(value: HdrMastering) =
            video(hevc.copy(details = hevc.details.copy(mastering = value)))["Mastering"]

        assertEquals("peak 4000 nits · black 1 nit", mastering(HdrMastering(maxNits = 4000, minNits = 1)))
        assertEquals("peak 1000 nits · black 5 nits", mastering(HdrMastering(maxNits = 1000, minNits = 5)))
        assertEquals("peak 1000 nits", mastering(HdrMastering(maxNits = 1000)))
        assertNull(mastering(HdrMastering(maxContentLight = 800)))
    }

    @Test
    fun `what isn't known isn't said`() {
        val bare = VideoDiagnostics("HEVC", 1920, 1080, null, null, null, null)

        val rows = video(bare)

        assertEquals(setOf("Codec", "Size", "Picture"), rows.keys)
    }

    @Test
    fun `a Dolby Vision stream says its profile and level`() {
        val dolbyVision =
            hevc.copy(
                hdr = HdrFormat.DOLBY_VISION,
                dolbyVisionProfile = "8.1",
                details = VideoDetails(codecString = "dvhe.08.06", dolbyVisionLevel = 6),
            )

        assertEquals("profile 8.1 · level 6", video(dolbyVision)["Dolby Vision"])
        assertEquals("HEVC · dvhe.08.06", video(dolbyVision)["Codec"])
        assertNull(video()["Dolby Vision"])
    }

    @Test
    fun `a bitrate the container declares says so, and one measured says that`() {
        val declared = TrackBitrate(declaredAverageBps = 24_100_000, declaredPeakBps = 40_000_000)
        val measured = MeasuredBitrate(recentBps = 21_400_000, averageBps = 19_800_000, peakBps = 38_200_000)

        assertEquals("24.1 Mb/s · peak 40.0 Mb/s (declared)", video(hevc.copy(bitrate = declared))["Bitrate"])
        assertEquals(
            "21.4 Mb/s · avg 19.8 · peak 38.2 (measured)",
            video(hevc.copy(bitrate = TrackBitrate(measured = measured)))["Bitrate"],
        )
        val both = video(hevc.copy(bitrate = declared.copy(measured = measured)))
        assertEquals("24.1 Mb/s · peak 40.0 Mb/s (declared)", both["Bitrate"])
        assertEquals("21.4 Mb/s · avg 19.8 · peak 38.2", both["Measured"])
    }

    @Test
    fun `the sound's bitrate is in kilobits`() {
        val bitrate = TrackBitrate(declaredAverageBps = 640_000)
        val measured = TrackBitrate(measured = MeasuredBitrate(4_212_000, 3_986_000, 6_118_000))

        assertEquals("640 kb/s (declared)", audio(trueHd.copy(bitrate = bitrate))["Bitrate"])
        assertEquals("4212 kb/s · avg 3986 · peak 6118 (measured)", audio(trueHd.copy(bitrate = measured))["Bitrate"])
    }

    @Test
    fun `the sound is told from the track to the device`() {
        val rows = audio()

        assertEquals("English · “TrueHD Atmos 7.1” · 2 of 6", rows["Track"])
        assertEquals("Dolby TrueHD Atmos · TrueHD", rows["Codec"])
        assertEquals("7.1 (8 ch) · 48 kHz · 24-bit", rows["Channels"])
        assertEquals("TrueHD 7.1 → FFmpeg → stereo", rows["Way out"])
        assertEquals("ffmpegLavc61.19.100-truehd · FFmpeg", rows["Decoder"])
        assertEquals("PCM 16-bit · 48 kHz · 7.1", rows["Output"])
        assertEquals("Bluetooth", rows["Device"])
        assertEquals("2", rows["Underruns"])
    }

    @Test
    fun `the way out says who mixed the sound down to stereo`() {
        val byVelvet =
            trueHd.copy(
                outputEncoding = "PCM float",
                output = AudioOutputDetails(48_000, 2, offload = false, tunneling = false),
                mixedDownBy = Downmixer.VELVET,
            )

        assertEquals("TrueHD 7.1 → FFmpeg → stereo, mixed by Velvet", audio(byVelvet)["Way out"])
        assertEquals("PCM float · 48 kHz · stereo", audio(byVelvet)["Output"])
        assertEquals(
            "TrueHD 7.1 → FFmpeg → stereo, mixed by the system",
            audio(trueHd.copy(mixedDownBy = Downmixer.SYSTEM))["Way out"],
        )
    }

    @Test
    fun `sound sent on as it is says passthrough, and a codec its box names alike is named once`() {
        val passthrough =
            trueHd.copy(
                isPassthrough = true,
                outputEncoding = "TrueHD",
                decoderName = null,
                output = AudioOutputDetails(192_000, 8, offload = false, tunneling = true),
                device = AudioDevice.HDMI_EARC,
            )
        val aac = trueHd.copy(codec = "AAC", track = trueHd.track?.copy(codecName = "AAC", atmos = false))

        assertEquals("TrueHD · 192 kHz · 7.1 · passthrough · tunneled", audio(passthrough)["Output"])
        assertEquals("HDMI eARC", audio(passthrough)["Device"])
        assertNull(audio(passthrough)["Decoder"])
        assertEquals("AAC", audio(aac)["Codec"])
    }

    @Test
    fun `subtitles say which track shows and where it came from, or Off, and the delays set`() {
        val shown = SubtitleDiagnostics("English · SDH · SRT", null, external = true, place = TrackPlace(24, 24))
        val known = SourceDiagnostics(tracks = TrackCounts(1, 6, 24))
        val delays = StatsContext(tuning = TuningUi(subtitleDelayMs = 120, audioDelayMs = -40))

        val rows = statsOf(PlaybackDiagnostics(subtitles = shown, source = known), delays).section("Subtitles")

        assertEquals("English · SDH · SRT · add-on · 24 of 24", rows["Track"])
        assertEquals("+120 ms", rows["Delay"])
        assertEquals("−40 ms", rows["Audio delay"])
        assertEquals("Off", statsOf(PlaybackDiagnostics(source = known)).section("Subtitles")["Track"])
        assertEquals(emptyMap<String, String>(), statsOf(PlaybackDiagnostics()).section("Subtitles"))
    }

    @Test
    fun `the source names the file, add-on, host, container, size, length and tracks`() {
        val about =
            ReleaseAboutUi(
                persistentListOf(),
                "Dune.Part.Two.2024.2160p.mkv",
                FileSize("58.2", "GB"),
                null,
                "AIOStreams",
            )
        val source = SourceDiagnostics("cdn.example.net", "Matroska", TrackCounts(1, 6, 1))
        val context = StatsContext(durationMs = (2 * 3600 + 46 * 60 + 12) * 1_000L, about = about)

        val stats = statsOf(PlaybackDiagnostics(source = source), context)
        val rows = stats.section("Source")

        assertEquals("Dune.Part.Two.2024.2160p.mkv", rows["File"])
        assertEquals(2, stats.first { it.name == "Source" }.rows.first { it.label == "File" }.maxLines)
        assertEquals("AIOStreams", rows["Add-on"])
        assertEquals("cdn.example.net", rows["Host"])
        assertEquals("Matroska", rows["Container"])
        assertEquals("58.2 GB", rows["Size"])
        assertEquals("2:46:12", rows["Duration"])
        assertEquals("1 video · 6 audio · 1 subtitle", rows["Tracks"])
    }

    @Test
    fun `the network tells the download, the buffer, the stalls and the start`() {
        val network =
            NetworkDiagnostics(
                currentBps = 184_000_000,
                averageBps = 4_200_000,
                downloadedBytes = 4_830_000_000,
                bufferedMs = 48_000,
                bufferedBytes = 112_000_000,
                stalls = 2,
                stalledMs = 3_400,
                startupMs = 1_840,
            )

        val rows = statsOf(PlaybackDiagnostics(network = network)).section("Network")

        assertEquals(listOf("Download", "Downloaded", "Buffer", "Stalls", "Startup"), rows.keys.toList())
        assertEquals("184 Mb/s now · 4.2 Mb/s average", rows["Download"])
        assertEquals("4.8 GB", rows["Downloaded"])
        assertEquals("48 s · 112 MB", rows["Buffer"])
        assertEquals("2 · 3.4 s", rows["Stalls"])
        assertEquals("1.8 s to first frame", rows["Startup"])
    }

    @Test
    fun `the download says over how many connections the read-ahead downloads, while it does`() {
        fun download(network: NetworkDiagnostics) = statsOf(PlaybackDiagnostics(network = network)).section("Network")

        assertEquals(
            "4.1 Mb/s now · 3 connections",
            download(NetworkDiagnostics(currentBps = 4_100_000, connections = 3))["Download"],
        )
        assertEquals(
            "4.1 Mb/s now · 1.7 Mb/s average · 1 connection",
            download(NetworkDiagnostics(currentBps = 4_100_000, averageBps = 1_700_000, connections = 1))["Download"],
        )
        assertEquals("1.7 Mb/s average", download(NetworkDiagnostics(averageBps = 1_700_000))["Download"])
    }

    @Test
    fun `the buffer says what is ahead in memory and what the storage buffer holds after it`() {
        val network =
            NetworkDiagnostics(
                bufferedMs = 48_000,
                bufferedBytes = 112_000_000,
                storageAhead = StorageAhead(bytes = 1_200_000_000, ms = 9 * 60_000L + 40_000),
            )
        fun buffer(network: NetworkDiagnostics) = statsOf(PlaybackDiagnostics(network = network)).section("Network")

        assertEquals("48 s in memory (112 MB) · 9 min on storage (1.2 GB)", buffer(network)["Buffer"])
        assertEquals(
            "48 s in memory (112 MB) · 40 s on storage (12 MB)",
            buffer(network.copy(storageAhead = StorageAhead(12_000_000, 40_000)))["Buffer"],
        )
        assertEquals(
            "48 s in memory (112 MB) · 1.2 GB on storage",
            buffer(network.copy(storageAhead = StorageAhead(1_200_000_000, null)))["Buffer"],
        )
        assertEquals(
            "48 s in memory (112 MB) · nothing on storage yet",
            buffer(network.copy(storageAhead = StorageAhead(0, 0)))["Buffer"],
        )
    }

    @Test
    fun `the storage buffer's size is told beside the device`() {
        val diagnostics = PlaybackDiagnostics(storage = StorageDiagnostics(1_600_000_000, 2_000_000_000))

        assertEquals("1.6 GB of 2.0 GB", statsOf(diagnostics).section("Display & device")["Storage buffer"])
        assertEquals(
            "0 MB of 4.0 GB",
            statsOf(PlaybackDiagnostics(storage = StorageDiagnostics(0, 4_000_000_000)))
                .section("Display & device")["Storage buffer"],
        )
    }

    @Test
    fun `the network tells the speed the connection in use usually sustains, once it has been measured`() {
        val network = NetworkDiagnostics(currentBps = 31_000_000, bufferedMs = 12_000)
        val wifi = StatsContext(usualSpeed = ConnectionSpeed(Transport.Wifi, 25_000_000))
        val mobile = StatsContext(usualSpeed = ConnectionSpeed(Transport.Cellular, 8_400_000))

        val rows = statsOf(PlaybackDiagnostics(network = network), wifi).section("Network")

        assertEquals(listOf("Download", "Usual speed", "Buffer"), rows.keys.toList())
        assertEquals("25 Mb/s (Wi-Fi)", rows["Usual speed"])
        assertEquals(
            "8.4 Mb/s (mobile data)",
            statsOf(PlaybackDiagnostics(network = network), mobile).section("Network")["Usual speed"],
        )
        assertNull(statsOf(PlaybackDiagnostics(network = network)).section("Network")["Usual speed"])
    }

    @Test
    fun `the screen is told wide, with its HDR, the frame-rate matching, the speed and the device`() {
        val diagnostics =
            PlaybackDiagnostics(
                display =
                    DisplayDiagnostics(DisplayModeInfo(1, 1080, 2400, 120f), setOf(HdrFormat.HDR10, HdrFormat.HLG)),
                device = DeviceDiagnostics("POCO 22021211RG", "17", "1.11.1"),
            )
        val context = StatsContext(tuning = TuningUi(speed = 1.25f), matchFrameRate = true)

        val rows = statsOf(diagnostics, context).section("Display & device")

        assertEquals("2400 × 1080 at 120 Hz", rows["Screen"])
        assertEquals("HDR10 · HLG", rows["HDR"])
        assertEquals("On · display at 120 Hz", rows["Rate match"])
        assertEquals("1.25×", rows["Speed"])
        assertEquals("POCO 22021211RG · Android 17 · Media3 1.11.1", rows["Device"])
        val sdr = diagnostics.copy(display = DisplayDiagnostics(DisplayModeInfo(1, 1920, 1080, 60f)))
        assertEquals("SDR only", statsOf(sdr, StatsContext(matchFrameRate = false)).section("Display & device")["HDR"])
        assertEquals(
            "Off",
            statsOf(sdr, StatsContext(matchFrameRate = false)).section("Display & device")["Rate match"],
        )
    }
}
