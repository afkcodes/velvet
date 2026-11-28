package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import codes.afk.velvet.core.common.redactedHost
import codes.afk.velvet.core.model.PlaybackRequest
import java.util.Locale

/**
 * What the controller reads off the player for one snapshot: the buffer, the screen, the tracks, the video decoder's
 * counters, the picture's size and layout and its part of the frame, and the time on the player's clock.
 */
@OptIn(UnstableApi::class)
internal class EngineReadings(
    val bufferedMs: Long,
    val display: DisplayDiagnostics = DisplayDiagnostics(),
    val bufferedBytes: Long? = null,
    val tracks: Tracks = Tracks.EMPTY,
    val videoCounters: DecoderCounters? = null,
    val videoSize: VideoSize = VideoSize.UNKNOWN,
    val layout: PictureLayout? = null,
    val pictureArea: PictureArea? = null,
    val nowMs: Long = 0,
)

/**
 * Listens to the player's analytics events and keeps what the stats overlay shows, in parts that each follow one kind
 * of event; [snapshot] puts them together with what the player and its [parts] say now. Events arrive on the
 * application (main) thread, and so does [snapshot], which runs only while someone collects the diagnostics.
 *
 * @param dolbyVisionDecoders reads the names of the device's Dolby Vision decoders: a Dolby Vision stream that another
 *   decoder plays is playing its base layer.
 * @param outputDevice reads the device the audio plays on ([PlaybackAudio.outputDevice]).
 */
@OptIn(UnstableApi::class)
internal class DiagnosticsCollector(
    private val dolbyVisionDecoders: () -> Set<String> = { emptySet() },
    outputDevice: () -> OutputDevice? = { null },
    private val parts: EngineParts = EngineParts(),
    private val hardware: DecoderHardware = DecoderHardware(),
) {
    val video = VideoTrace()
    val audio = AudioTrace(outputDevice, readMixedByVelvet = { parts.mix.active }, readRoute = { parts.routes.opened })
    val bandwidth = BandwidthTrace()
    val timing = TimingTrace()
    private val recent = RecentRate()
    private var host: String? = null
    private var externalSubtitles: Set<String> = emptySet()

    /** Every listener to register on the player. */
    val listeners: List<AnalyticsListener> = listOf(video, audio, bandwidth, timing, parts.start)

    /** Forgets everything about the previous media; [request] is prepared next, at [atMs] on the player's clock. */
    fun reset(request: PlaybackRequest? = null, atMs: Long? = null) {
        video.reset()
        audio.reset()
        bandwidth.reset()
        recent.reset()
        timing.reset(atMs)
        parts.reset()
        parts.start.begin(request, atMs)
        // The link's host alone is kept (its path and query carry tokens), and a Tailscale host only as `tailnet`.
        host = request?.url?.let(TrackMapping::hostOf)?.let(::redactedHost)
        externalSubtitles = request?.subtitles.orEmpty().map { it.id }.toSet()
    }

    fun snapshot(readings: EngineReadings): PlaybackDiagnostics {
        val tracks = TrackFacts.of(readings.tracks)
        val locale = Locale.getDefault()
        return PlaybackDiagnostics(
            video = video.format?.let { videoOf(it, readings) },
            audio = audio.format?.let { audioOf(it, tracks?.audio, locale) },
            subtitles =
                tracks?.subtitle?.let { format ->
                    tracks.subtitlePlace?.let { TrackMapping.subtitle(format, it, externalSubtitles, locale) }
                },
            source =
                SourceDiagnostics(
                    host = host,
                    container = TrackMapping.containerName((video.format ?: audio.format)?.containerMimeType),
                    tracks = tracks?.counts,
                ),
            network = networkOf(readings),
            display = readings.display,
            device = DeviceFacts.current,
            storage = parts.storage.buffer,
        )
    }

    private fun videoOf(format: Format, readings: EngineReadings): VideoDiagnostics {
        val base = DiagnosticsMapping.video(format, video.decoder, dolbyVisionDecoders())
        val size = readings.videoSize
        return base.copy(
            dolbyVisionConversion =
                base.dolbyVisionConversion?.copy(
                    framesConverted = parts.conversion.framesConverted,
                    rpusFailed = parts.conversion.rpusFailed,
                ),
            bitrate = base.bitrate.copy(measured = parts.tracks.of(format, C.TRACK_TYPE_VIDEO)?.read()),
            decoder = video.decoder?.let { DecoderDetails(hardware.of(it, format), video.decoderInitMs) },
            frames = readings.videoCounters?.let(::framesOf),
            pictureAspect = readings.pictureArea?.let { pictureAspect(size, it) },
            shown =
                readings.layout?.let {
                    val mode = readings.display.mode
                    shownPicture(size.width, size.height, size.pixelWidthHeightRatio, it, mode, readings.pictureArea)
                },
        )
    }

    /** The picture's own shape when bars in the frame leave it smaller than the frame; null when they don't. */
    private fun pictureAspect(size: VideoSize, area: PictureArea): Float? {
        val frame = size.displayAspect() ?: return null
        return if (area == PictureArea.Whole) null else frame * area.width / area.height
    }

    private fun audioOf(format: Format, place: TrackPlace?, locale: Locale): AudioDiagnostics {
        val output = audio.output
        val base =
            DiagnosticsMapping.audio(
                format,
                output?.encoding,
                audio.decoder,
                output?.channelConfig,
                audio.device?.maxChannels,
                audio.mixedByVelvet,
            )
        return base.copy(
            track = TrackMapping.audioTrack(format, place, locale),
            bitrate = base.bitrate.copy(measured = parts.tracks.of(format, C.TRACK_TYPE_AUDIO)?.read()),
            output = output?.let(TrackMapping::audioOutput),
            device = audio.device?.kind,
            underruns = audio.underruns,
        )
    }

    private fun networkOf(readings: EngineReadings): NetworkDiagnostics =
        NetworkDiagnostics(
            currentBps = recent.bitsPerSecond(readings.nowMs, parts.downloads.downloadedBytes),
            averageBps = bandwidth.averageBps(),
            downloadedBytes = parts.downloads.downloadedBytes,
            bufferedMs = readings.bufferedMs,
            bufferedBytes = readings.bufferedBytes,
            stalls = timing.stalls,
            stalledMs = timing.stalledMs(readings.nowMs),
            startupMs = timing.startupMs,
            start = parts.start.timeline,
            storageAhead = parts.storage.ahead,
            connections = parts.readAhead.connections,
            measuringConnections = parts.readAhead.measuring,
        )

    private fun framesOf(counters: DecoderCounters): FrameCounts =
        FrameCounts(
            rendered = counters.renderedOutputBufferCount,
            dropped = counters.droppedBufferCount,
            skipped = counters.skippedOutputBufferCount,
            mostDroppedInARow = counters.maxConsecutiveDroppedBufferCount,
        )
}
