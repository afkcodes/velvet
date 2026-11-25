package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime
import androidx.media3.exoplayer.audio.AudioSink

/**
 * Listens to the player's analytics events and keeps what the stats overlay shows, in three parts that each follow one
 * kind of event. Events arrive on the application (main) thread, and so does [snapshot].
 *
 * @param dolbyVisionDecoders reads the names of the device's Dolby Vision decoders: a Dolby Vision stream that another
 *   decoder plays is playing its base layer.
 * @param deviceChannels reads the most channels the audio's output device takes ([PlaybackAudio.deviceChannels]).
 */
@OptIn(UnstableApi::class)
internal class DiagnosticsCollector(
    private val dolbyVisionDecoders: () -> Set<String> = { emptySet() },
    deviceChannels: () -> Int? = { null },
) {
    val video = VideoTrace()
    val audio = AudioTrace(deviceChannels)
    val bandwidth = BandwidthTrace()

    /** Every listener to register on the player. */
    val listeners: List<AnalyticsListener> = listOf(video, audio, bandwidth)

    /** Forgets everything about the previous media. */
    fun reset() {
        video.reset()
        audio.reset()
        bandwidth.reset()
    }

    fun snapshot(
        bufferedDurationMs: Long,
        displayMode: DisplayModeInfo?,
        displayHdrFormats: Set<HdrFormat> = emptySet(),
    ): PlaybackDiagnostics =
        PlaybackDiagnostics(
            video = video.format?.let { DiagnosticsMapping.video(it, video.decoder, dolbyVisionDecoders()) },
            audio =
                audio.format?.let {
                    DiagnosticsMapping.audio(
                        it,
                        audio.outputEncoding,
                        audio.decoder,
                        audio.outputChannelMask,
                        audio.deviceChannels,
                    )
                },
            currentBitrateBps = bandwidth.currentBps,
            averageBitrateBps = bandwidth.averageBps(),
            bufferedDurationMs = bufferedDurationMs,
            droppedFrames = video.droppedFrames,
            displayMode = displayMode,
            displayHdrFormats = displayHdrFormats,
        )
}

/** The video format, its decoder and the frames dropped so far. */
@OptIn(UnstableApi::class)
internal class VideoTrace : AnalyticsListener {
    var format: Format? = null
        private set

    var decoder: String? = null
        private set

    var droppedFrames = 0
        private set

    fun reset() {
        format = null
        decoder = null
        droppedFrames = 0
    }

    override fun onVideoInputFormatChanged(eventTime: EventTime, format: Format, reuse: DecoderReuseEvaluation?) {
        this.format = format
    }

    override fun onVideoDecoderInitialized(
        eventTime: EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        decoder = decoderName
    }

    override fun onVideoDecoderReleased(eventTime: EventTime, decoderName: String) {
        decoder = null
    }

    override fun onVideoDisabled(eventTime: EventTime, decoderCounters: DecoderCounters) {
        format = null
        decoder = null
    }

    override fun onDroppedVideoFrames(eventTime: EventTime, droppedFrames: Int, elapsedMs: Long) {
        this.droppedFrames += droppedFrames
    }
}

/**
 * The audio format, its decoder (none when passing through), the encoding and channels the audio output was opened
 * with, and how many channels its device takes ([readDeviceChannels], read when the output opens).
 */
@OptIn(UnstableApi::class)
internal class AudioTrace(private val readDeviceChannels: () -> Int? = { null }) : AnalyticsListener {
    var format: Format? = null
        private set

    var decoder: String? = null
        private set

    var outputEncoding: Int? = null
        private set

    var outputChannelMask: Int? = null
        private set

    var deviceChannels: Int? = null
        private set

    fun reset() {
        format = null
        decoder = null
        outputEncoding = null
        outputChannelMask = null
        deviceChannels = null
    }

    override fun onAudioInputFormatChanged(eventTime: EventTime, format: Format, reuse: DecoderReuseEvaluation?) {
        this.format = format
    }

    override fun onAudioDecoderInitialized(
        eventTime: EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        decoder = decoderName
    }

    override fun onAudioDecoderReleased(eventTime: EventTime, decoderName: String) {
        decoder = null
    }

    override fun onAudioTrackInitialized(eventTime: EventTime, audioTrackConfig: AudioSink.AudioTrackConfig) {
        outputEncoding = audioTrackConfig.encoding
        outputChannelMask = audioTrackConfig.channelConfig
        deviceChannels = readDeviceChannels()
    }

    override fun onAudioDisabled(eventTime: EventTime, decoderCounters: DecoderCounters) {
        reset()
    }
}

/** Download throughput: the player's latest estimate, and the average over everything loaded since the reset. */
@OptIn(UnstableApi::class)
internal class BandwidthTrace : AnalyticsListener {
    var currentBps: Long? = null
        private set

    private var loadedBytes = 0L
    private var loadTimeMs = 0L

    fun reset() {
        currentBps = null
        loadedBytes = 0
        loadTimeMs = 0
    }

    fun averageBps(): Long? = if (loadTimeMs > 0) loadedBytes * BITS_PER_BYTE * MS_PER_SECOND / loadTimeMs else null

    override fun onBandwidthEstimate(
        eventTime: EventTime,
        totalLoadTimeMs: Int,
        totalBytesLoaded: Long,
        bitrateEstimate: Long,
    ) {
        currentBps = bitrateEstimate.takeIf { it > 0 }
        loadTimeMs += totalLoadTimeMs
        loadedBytes += totalBytesLoaded
    }

    private companion object {
        const val BITS_PER_BYTE = 8L
        const val MS_PER_SECOND = 1_000L
    }
}
