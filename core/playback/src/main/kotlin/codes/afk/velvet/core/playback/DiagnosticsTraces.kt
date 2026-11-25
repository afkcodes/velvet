package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime
import androidx.media3.exoplayer.audio.AudioSink

/** The video format, its decoder and how long the decoder took to start. */
@OptIn(UnstableApi::class)
internal class VideoTrace : AnalyticsListener {
    var format: Format? = null
        private set

    var decoder: String? = null
        private set

    var decoderInitMs: Long? = null
        private set

    fun reset() {
        format = null
        decoder = null
        decoderInitMs = null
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
        decoderInitMs = initializationDurationMs
    }

    override fun onVideoDecoderReleased(eventTime: EventTime, decoderName: String) {
        decoder = null
        decoderInitMs = null
    }

    override fun onVideoDisabled(eventTime: EventTime, decoderCounters: DecoderCounters) = reset()
}

/** The device the audio output plays on: its kind, and the most channels it takes; each null when not known. */
internal data class OutputDevice(val kind: AudioDevice?, val maxChannels: Int?)

/**
 * The audio format, its decoder (none when passing through), how the audio output was opened, the device it plays on
 * ([readDevice], read when the output opens) and how often it ran dry.
 */
@OptIn(UnstableApi::class)
internal class AudioTrace(private val readDevice: () -> OutputDevice? = { null }) : AnalyticsListener {
    var format: Format? = null
        private set

    var decoder: String? = null
        private set

    var output: AudioSink.AudioTrackConfig? = null
        private set

    var device: OutputDevice? = null
        private set

    var underruns = 0
        private set

    fun reset() {
        clearTrack()
        underruns = 0
    }

    private fun clearTrack() {
        format = null
        decoder = null
        output = null
        device = null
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
        output = audioTrackConfig
        device = readDevice()
    }

    override fun onAudioUnderrun(
        eventTime: EventTime,
        bufferSize: Int,
        bufferSizeMs: Long,
        elapsedSinceLastFeedMs: Long,
    ) {
        underruns++
    }

    // The renderer goes when another track or new media takes its place; the underruns so far still count.
    override fun onAudioDisabled(eventTime: EventTime, decoderCounters: DecoderCounters) = clearTrack()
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
