package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioOutput
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.ForwardingAudioOutput
import androidx.media3.exoplayer.audio.ForwardingAudioOutputProvider
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Where the float Media3's sink writes becomes what the output takes: Media3's own AudioTrack output, opened in the
 * encoding [routes] picks for decoded sound of the layout ([PcmRoute]), so multichannel keeps the direct route a 16-bit
 * sink had. The sink underneath [ShapingSink] goes on writing float and never knows: it can't write 24- or 32-bit
 * integers itself (with float output on it turns them into float, `ToFloatPcmAudioProcessor`; off, it truncates to 16
 * bits). A bitstream is opened as the sink asks.
 */
@OptIn(UnstableApi::class)
internal class RoutedOutputs(outputs: AudioOutputProvider, private val routes: SoundRoutes) :
    ForwardingAudioOutputProvider(outputs) {
    override fun getAudioOutput(config: AudioOutputProvider.OutputConfig): AudioOutput {
        val route =
            if (config.encoding == C.ENCODING_PCM_FLOAT) routes.routeFor(config.channelMask, config.sampleRate)
            else null
        routes.opened = route
        return when {
            route == null -> super.getAudioOutput(config)
            route.encoding == C.ENCODING_PCM_FLOAT -> RoutedOutput(super.getAudioOutput(config), route, routes, null)
            else ->
                RoutedOutput(
                    super.getAudioOutput(trackConfig(config, route)),
                    route,
                    routes,
                    PcmQuantizer(route.encoding),
                )
        }
    }

    // The float output's config, in the route's encoding, with a buffer as long in time.
    private fun trackConfig(
        config: AudioOutputProvider.OutputConfig,
        route: PcmRoute,
    ): AudioOutputProvider.OutputConfig {
        val samples = config.bufferSize / FLOAT_BYTES
        return config
            .buildUpon()
            .setEncoding(route.encoding)
            .setBufferSize(samples * PcmQuantizer.bytesOf(route.encoding))
            .build()
    }

    private companion object {
        const val FLOAT_BYTES = 4
    }
}

/**
 * An output opened for [route]: the float the sink writes goes on as it is, or quantized ([quantizer]) when the route
 * takes integers. Asked whether it can take a new configuration, it also asks whether the route is still the one it was
 * opened for (the output's device may have changed), so the sink opens it again when the route has moved.
 */
@OptIn(UnstableApi::class)
private class RoutedOutput(
    output: AudioOutput,
    private val route: PcmRoute,
    private val routes: SoundRoutes,
    private val quantizer: PcmQuantizer?,
) : ForwardingAudioOutput(output) {
    // What has been quantized and not yet taken by the AudioTrack.
    private var pending: ByteBuffer = EMPTY

    override fun write(buffer: ByteBuffer, encodedAccessUnitCount: Int, presentationTimeUs: Long): Boolean {
        val quantizer = quantizer ?: return super.write(buffer, encodedAccessUnitCount, presentationTimeUs)
        if (!pending.hasRemaining()) quantize(buffer, quantizer)
        // The sink counts the float as written once it is quantized; it holds on until all of it is in the AudioTrack.
        val written = !pending.hasRemaining() || super.write(pending, encodedAccessUnitCount, presentationTimeUs)
        return written && !buffer.hasRemaining()
    }

    override fun flush() {
        pending.position(0).limit(0)
        super.flush()
    }

    override fun canReuseAudioOutput(
        currentConfig: AudioOutputProvider.OutputConfig,
        newFormat: AudioOutputProvider.FormatConfig,
        newConfig: AudioOutputProvider.OutputConfig,
    ): Boolean =
        super.canReuseAudioOutput(currentConfig, newFormat, newConfig) &&
            routes.routeFor(newConfig.channelMask, newConfig.sampleRate) == route

    private fun quantize(floats: ByteBuffer, quantizer: PcmQuantizer) {
        val bytes = floats.remaining() / FLOAT_BYTES * PcmQuantizer.bytesOf(quantizer.encoding)
        if (pending.capacity() < bytes) pending = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())
        pending.clear()
        quantizer.write(floats, pending)
        pending.flip()
    }

    private companion object {
        const val FLOAT_BYTES = 4
        val EMPTY: ByteBuffer = ByteBuffer.allocateDirect(0)
    }
}
