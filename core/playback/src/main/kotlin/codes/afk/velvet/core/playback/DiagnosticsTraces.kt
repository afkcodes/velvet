package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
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
 * ([readDevice], read when the output opens), whether Velvet mixed it down for it ([readMixedByVelvet], read then too)
 * and how often it ran dry. Decoded sound's output says the encoding the AudioTrack was opened in ([readRoute]):
 * Media3's sink reports the float it writes, which Velvet's output quantizes for a direct route that takes integers.
 */
@OptIn(UnstableApi::class)
internal class AudioTrace(
    private val readDevice: () -> OutputDevice? = { null },
    private val readMixedByVelvet: () -> Boolean = { false },
    private val readRoute: () -> PcmRoute? = { null },
) : AnalyticsListener {
    var format: Format? = null
        private set

    var decoder: String? = null
        private set

    var output: AudioSink.AudioTrackConfig? = null
        private set

    var device: OutputDevice? = null
        private set

    var mixedByVelvet = false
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
        mixedByVelvet = false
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
        val route = readRoute()?.takeIf { audioTrackConfig.encoding == C.ENCODING_PCM_FLOAT }
        output =
            route?.let {
                audioTrackConfig.run {
                    AudioSink.AudioTrackConfig(it.encoding, sampleRate, channelConfig, tunneling, offload, bufferSize)
                }
            } ?: audioTrackConfig
        device = readDevice()
        mixedByVelvet = readMixedByVelvet()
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

/**
 * The player's own download throughput on average, over everything it loaded from the network since the reset. Its
 * read-ahead's downloads are not among it: they go round the player's bandwidth meter.
 */
@OptIn(UnstableApi::class)
internal class BandwidthTrace : AnalyticsListener {
    private var loadedBytes = 0L
    private var loadTimeMs = 0L

    fun reset() {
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
        loadTimeMs += totalLoadTimeMs
        loadedBytes += totalBytesLoaded
    }

    private companion object {
        const val BITS_PER_BYTE = 8L
        const val MS_PER_SECOND = 1_000L
    }
}

/**
 * What came from the network lately: the growth of a byte count (the download meter's, so the player's loads and its
 * read-ahead's over every connection) over about the last [windowMs], from what it was at each snapshot. Fed only while
 * the stats show; not thread-safe.
 */
internal class RecentRate(private val windowMs: Long = WINDOW_MS) {
    private val samples = ArrayDeque<Sample>()

    fun reset() = samples.clear()

    /**
     * Notes [bytes] at [nowMs] (a monotonic clock) and says how fast they came since the oldest note in the window, in
     * bits a second; null with none to compare, and when none came.
     */
    fun bitsPerSecond(nowMs: Long, bytes: Long): Long? {
        samples.removeAll { nowMs - it.ms > windowMs || it.ms > nowMs || it.bytes > bytes }
        samples.addLast(Sample(nowMs, bytes))
        val first = samples.first()
        val spanMs = nowMs - first.ms
        val came = bytes - first.bytes
        return if (spanMs > 0 && came > 0) came * BITS_PER_BYTE * MS_PER_SECOND / spanMs else null
    }

    private class Sample(val ms: Long, val bytes: Long)

    private companion object {
        const val WINDOW_MS = 5_000L
        const val BITS_PER_BYTE = 8L
        const val MS_PER_SECOND = 1_000L
    }
}
