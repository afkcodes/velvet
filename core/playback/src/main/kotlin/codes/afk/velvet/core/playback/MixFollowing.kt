package codes.afk.velvet.core.playback

import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.util.SpatializerWrapper
import codes.afk.velvet.core.common.Logger
import java.nio.ByteBuffer

/**
 * What the output Velvet's sound plays on now can do with a layout, as [mixDownChannels] reads it: the most channels
 * its device takes (null when the system doesn't say), whether the system spatializes the layout there, and whether
 * this is a television.
 */
internal data class OutputFacts(val deviceChannels: Int?, val spatialized: Boolean, val television: Boolean)

/** Reads [OutputFacts] for a decoded layout of `channels` at `sampleRate`, fresh each time it is asked. */
internal fun interface OutputReader {
    fun read(channels: Int, sampleRate: Int): OutputFacts
}

/**
 * [OutputFacts] from the system: the device from [PlaybackAudio.outputDevice] (its channel counts, a USB headset's from
 * its profiles), and the spatializer by Media3's own rule (`SpatializerWrapper.canBeSpatialized`, the one
 * `DefaultTrackSelector` uses: spatialization supported, available and enabled for the output, and the layout one it
 * spatializes; never on a television, as there). A few calls to the audio service, no permission.
 */
@OptIn(UnstableApi::class)
internal class SystemOutput(private val context: Context) : OutputReader {
    // Read on the playback thread, when the first output is decided: the player is built on the main thread.
    private val television by lazy { Util.isTv(context) }
    private var spatializer: SpatializerWrapper? = null

    override fun read(channels: Int, sampleRate: Int): OutputFacts =
        OutputFacts(
            deviceChannels = PlaybackAudio.outputDevice(context)?.maxChannels,
            spatialized = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2 && spatialized(channels, sampleRate),
            television = television,
        )

    @RequiresApi(Build.VERSION_CODES.S_V2)
    private fun spatialized(channels: Int, sampleRate: Int): Boolean {
        val wrapper = spatializer ?: SpatializerWrapper(context, null, television).also { spatializer = it }
        val layout =
            Format.Builder()
                .setSampleMimeType(MimeTypes.AUDIO_RAW)
                .setChannelCount(channels)
                .setSampleRate(sampleRate)
                .build()
        return wrapper.canBeSpatialized(PlaybackAudio.attributes, layout)
    }
}

/**
 * Whether Velvet mixes the sound down now, and to how many channels: decided by [MixFollowingSink] for the format the
 * sink is configured with, read by [SoundShapingProcessor] as the sink configures it, and by the stats on the main
 * thread.
 */
internal class MixDown {
    /** The channels Velvet mixes the sound down to ([mixDownChannels]: 2 or 6), or null while it plays its own. */
    @Volatile var channels: Int? = null

    /** Whether Velvet mixes the sound down now. */
    val active: Boolean
        get() = channels != null

    /** True only while [DeviceAudioRenderer] configures the sink for a Dolby stream the device decodes itself. */
    var configuringDeviceDolby: Boolean = false
}

/**
 * Velvet's choices about a configuration's output, from what the output takes now: whether it mixes the sound down and
 * to what ([mixDownChannels], from the device's channels and the spatializer, [output], and the profile build's
 * listening test in [tuning]), and in which encoding decoded sound leaves for it ([PcmRoute], from its direct routes,
 * [routes]). [effects] describes the system's own downmix, for the log when the listening test hands it the channels.
 */
@OptIn(UnstableApi::class)
internal class OutputChooser(
    private val output: OutputReader,
    private val routes: SoundRoutes,
    private val tuning: PlaybackTuning,
    private val effects: () -> String = SystemEffects::describe,
) {
    /** The mix for [config] (null for none); [deviceDolby] when the device's own decoder plays a Dolby stream. */
    fun mixFor(config: AudioSink.AudioSinkConfig, deviceDolby: Boolean): Int? {
        val channels = channelsOf(config)
        val facts = output.read(channels, config.format.sampleRate)
        return mixDownChannels(
            channels,
            facts.deviceChannels,
            facts.spatialized,
            passthrough = isBitstream(config),
            deviceDolbyDecoder = deviceDolby,
            television = facts.television,
            handedToSystem = tuning.handMultichannelToSystem,
        )
    }

    /**
     * How the system mixes [config]'s channels when the listening test hands them to it as they are, for the log; null
     * when it doesn't (a bitstream, stereo, the test off).
     */
    fun handedToSystem(config: AudioSink.AudioSinkConfig): String? =
        if (!isBitstream(config) && channelsOf(config) > Downmix.STEREO && tuning.handMultichannelToSystem) {
            "the listening test hands ${channelsOf(config)} ch to the system as they are: ${effects()}"
        } else {
            null
        }

    /** The route of [config]'s decoded sound mixed down to [mix]; null for a bitstream, which goes as it is. */
    fun routeFor(config: AudioSink.AudioSinkConfig, mix: Int?): PcmRoute? =
        if (isBitstream(config)) {
            null
        } else {
            routes.routeFor(stageChannelMask(config.format, outputChannels(config, mix)), config.format.sampleRate)
        }

    /**
     * Whether the mix can change with the output: Velvet would mix the layout for a plain stereo output. A bitstream,
     * the device's own Dolby decoding, stereo and mono never read the output again while they play.
     */
    fun mixFollows(config: AudioSink.AudioSinkConfig, deviceDolby: Boolean): Boolean =
        mixDownChannels(
            channelsOf(config),
            Downmix.STEREO,
            spatialized = false,
            passthrough = isBitstream(config),
            deviceDolbyDecoder = deviceDolby,
            television = false,
        ) != null

    /** Whether the route can change with the output: decoded sound of more than two channels after the mix. */
    fun routeFollows(config: AudioSink.AudioSinkConfig, mix: Int?): Boolean =
        !isBitstream(config) && outputChannels(config, mix) > Downmix.STEREO

    private fun isBitstream(config: AudioSink.AudioSinkConfig) = config.format.sampleMimeType != MimeTypes.AUDIO_RAW

    // What reaches the processor: the decoder's channels, or as many as the sink's channel mapping keeps.
    private fun channelsOf(config: AudioSink.AudioSinkConfig): Int =
        config.outputChannelMapping?.length() ?: config.format.channelCount

    private fun outputChannels(config: AudioSink.AudioSinkConfig, mix: Int?): Int =
        channelsOf(config).let { Downmix.of(it, mix)?.outputChannels ?: it }
}

/**
 * Decides, for each configuration, whether Velvet mixes the sound down and to what (kept in [mix] for the processor and
 * the stats) and the route decoded sound takes ([OutputChooser]), and keeps both true while the film plays: when the
 * output changes (headphones in, a USB headset, the spatializer turned on, a receiver whose HDMI takes another encoding
 * directly), the sink is configured again with the same format, so the processor takes the new mix and the output opens
 * again on the new route ([RoutedOutputs]). Media3 doesn't do that itself: a change of audio capabilities only
 * reselects the tracks, and a routing change that leaves them equal (speaker to headphones) tells nothing.
 *
 * The output is read again at most every [FOLLOW_EVERY_MS], between buffers, and only for a configuration whose mix or
 * route can change; a stereo film never asks. A change mid-film costs the output's own restart, as any change of format
 * does: the sound before it plays out first, to its last frame ([ShapingSink]).
 */
@OptIn(UnstableApi::class)
internal class MixFollowingSink(
    sink: AudioSink,
    private val mix: MixDown,
    private val chooser: OutputChooser,
    private val logger: Logger,
    private val nowMs: () -> Long = SystemClock::elapsedRealtime,
) : ForwardingAudioSink(sink) {
    private var config: AudioSink.AudioSinkConfig? = null
    private var route: PcmRoute? = null
    private var deviceDolby = false
    private var readAtMs = 0L

    // Between a buffer handed in part and the rest of it, the sink can't take a new configuration.
    private var midBuffer = false

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        config = audioSinkConfig
        deviceDolby = mix.configuringDeviceDolby
        decide(audioSinkConfig, readOutput = true)
        report(audioSinkConfig)
        super.configure(audioSinkConfig)
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (!midBuffer) follow()
        val handled = super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        midBuffer = !handled
        return handled
    }

    override fun flush() {
        midBuffer = false
        super.flush()
    }

    override fun reset() {
        midBuffer = false
        config = null
        route = null
        mix.channels = null
        super.reset()
    }

    private fun follow() {
        val config = config
        if (config != null && nowMs() - readAtMs >= FOLLOW_EVERY_MS) {
            val readOutput = chooser.mixFollows(config, deviceDolby)
            if (readOutput || chooser.routeFollows(config, mix.channels)) {
                val was = mix.channels to route
                if (decide(config, readOutput) != was) configureAgain(config, was)
            }
        }
    }

    private fun configureAgain(config: AudioSink.AudioSinkConfig, was: Pair<Int?, PcmRoute?>) {
        report(config)
        try {
            super.configure(config)
        } catch (e: AudioSink.ConfigurationException) {
            // The output can't take the new layout: it plays on as it was configured, which it took before.
            val refused = if (was.first == null) "Velvet's mix" else "the sound's own channels"
            logger.warn(TAG, "the output refused $refused, so it plays on as it was: $e")
            mix.channels = was.first
            route = was.second
            super.configure(config)
        }
    }

    private fun report(config: AudioSink.AudioSinkConfig) {
        chooser.handedToSystem(config)?.let { logger.debug(TAG, it) }
    }

    // The mix (read from the output when [readOutput], else kept) and the route, now.
    private fun decide(config: AudioSink.AudioSinkConfig, readOutput: Boolean): Pair<Int?, PcmRoute?> {
        readAtMs = nowMs()
        if (readOutput) mix.channels = chooser.mixFor(config, deviceDolby)
        route = chooser.routeFor(config, mix.channels)
        return mix.channels to route
    }

    internal companion object {
        const val FOLLOW_EVERY_MS = 1_000L
        private const val TAG = "MixDown"
    }
}
