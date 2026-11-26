package codes.afk.velvet.feature.player.preview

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
import codes.afk.velvet.core.playback.DolbyVisionConversion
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
import codes.afk.velvet.feature.player.ReleaseAboutUi
import codes.afk.velvet.feature.player.StatSection
import codes.afk.velvet.feature.player.StatsContext
import codes.afk.velvet.feature.player.TuningUi
import codes.afk.velvet.feature.player.statsOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * The stats of a made-up 4K Dolby Vision profile 7 remux with TrueHD Atmos, every fact known, as the phone and a
 * television would show them. Built through [statsOf], so a screenshot shows the words the panel really writes.
 */
internal object StatsSamples {
    private const val EPISODE_MS = (49 * 60 + 16) * 1_000L

    private val video =
        VideoDiagnostics(
            codec = "HEVC",
            widthPx = 3840,
            heightPx = 2160,
            frameRate = 23.976f,
            hdr = HdrFormat.DOLBY_VISION,
            dolbyVisionProfile = "7",
            decoderName = "c2.dolby.decoder.hevc",
            dolbyVisionConversion = DolbyVisionConversion("8.1", "libdovi 3.4.0", 26_208, 0),
            details =
                VideoDetails(
                    codecString = "dvhe.08.06",
                    bitDepth = 10,
                    colour = VideoColour("BT.2020", "PQ", "Limited"),
                    mastering = HdrMastering(1_000, 0, 1_412, 386),
                    dolbyVisionLevel = 6,
                ),
            bitrate = TrackBitrate(measured = MeasuredBitrate(58_400_000, 52_100_000, 96_800_000)),
            decoder = DecoderDetails(hardware = true, initMs = 38),
            frames = FrameCounts(rendered = 26_208, dropped = 3, skipped = 0, mostDroppedInARow = 2),
            shown = ShownPicture(1920, 1080, PictureFit.Fit),
        )

    private val audio =
        AudioDiagnostics(
            codec = "TrueHD",
            channels = 8,
            sampleRateHz = 48_000,
            isPassthrough = false,
            outputEncoding = "PCM 16-bit",
            decoderName = "ffmpegLavc61.19.100-truehd",
            outputChannels = 2,
            track =
                AudioTrackDetails(
                    language = "English",
                    title = "TrueHD Atmos 7.1",
                    codecName = "Dolby TrueHD",
                    atmos = true,
                    bitDepth = null,
                    place = TrackPlace(1, 6),
                ),
            bitrate = TrackBitrate(measured = MeasuredBitrate(4_212_000, 3_986_000, 6_118_000)),
            output = AudioOutputDetails(48_000, 8, offload = false, tunneling = false),
            device = AudioDevice.SPEAKER,
        )

    private val phone =
        PlaybackDiagnostics(
            video = video,
            audio = audio,
            subtitles = SubtitleDiagnostics("English · SDH · SRT", null, external = true, place = TrackPlace(24, 24)),
            source =
                SourceDiagnostics("cdn.example.net", "Matroska", TrackCounts(video = 1, audio = 6, subtitles = 24)),
            network =
                NetworkDiagnostics(
                    currentBps = 184_000_000,
                    averageBps = 142_000_000,
                    downloadedBytes = 4_830_000_000,
                    bufferedMs = 48_000,
                    bufferedBytes = 112_000_000,
                    stalls = 1,
                    stalledMs = 2_400,
                    startupMs = 1_840,
                    // The remux runs at about 10.7 MB a second, so 1.2 GB ahead is not quite two minutes.
                    storageAhead = StorageAhead(bytes = 1_200_000_000, ms = 112_000),
                    connections = 3,
                ),
            display =
                DisplayDiagnostics(
                    DisplayModeInfo(1, 1080, 2400, 120f),
                    setOf(HdrFormat.DOLBY_VISION, HdrFormat.HDR10_PLUS, HdrFormat.HDR10, HdrFormat.HLG),
                ),
            device = DeviceDiagnostics("POCO 22021211RG", "17", "1.11.1"),
            storage = StorageDiagnostics(usedBytes = 1_640_000_000, budgetBytes = 2_000_000_000),
        )

    // A television with a Dolby Vision decoder of its own, sending the sound to a receiver as it is.
    private val television =
        phone.copy(
            video =
                video.copy(decoderName = "c2.amlogic.dvhe.decoder", shown = ShownPicture(3840, 2160, PictureFit.Fit)),
            audio =
                audio.copy(
                    isPassthrough = true,
                    outputEncoding = "TrueHD",
                    decoderName = null,
                    outputChannels = null,
                    device = AudioDevice.HDMI_EARC,
                ),
            display =
                DisplayDiagnostics(
                    DisplayModeInfo(2, 3840, 2160, 23.976f),
                    setOf(HdrFormat.DOLBY_VISION, HdrFormat.HDR10),
                ),
            device = DeviceDiagnostics("Amazon AFTKRT", "11", "1.11.1"),
        )

    private val context =
        StatsContext(
            durationMs = EPISODE_MS,
            about =
                ReleaseAboutUi(
                    persistentListOf("4K", "Dolby Vision", "Atmos"),
                    "Severance.S02E03.Who.Is.Alive.2160p.UHD.BluRay.REMUX.DV.HDR10.HEVC.TrueHD.Atmos.7.1-VELVET.mkv",
                    FileSize("31.6", "GB"),
                    "RealDebrid",
                    "AIOStreams",
                ),
            tuning = TuningUi(subtitleDelayMs = 120),
            matchFrameRate = true,
            usualSpeed = ConnectionSpeed(Transport.Wifi, 118_000_000),
        )

    val phoneStats: ImmutableList<StatSection> = statsOf(phone, context).toImmutableList()

    val televisionStats: ImmutableList<StatSection> = statsOf(television, context).toImmutableList()
}
