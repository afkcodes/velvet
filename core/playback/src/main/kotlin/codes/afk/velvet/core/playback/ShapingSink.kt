package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import codes.afk.velvet.core.common.Logger
import java.nio.ByteBuffer

/**
 * Velvet's stage in front of Media3's sink, where decoded sound is shaped and its speed changed, in float, before the
 * sink underneath ([inner], a `DefaultAudioSink` with float output, whose own processors then never run) writes it to
 * the output as float. Media3's sink can't do this itself: with float output off it rounds everything to 16 bits before
 * its processors (`ToInt16PcmAudioProcessor` truncates 24- and 32-bit sound and clamps float's overshoot) and has the
 * decoders give 16 bits; with it on it skips its processors for float and high-resolution sound, speed included.
 *
 * For decoded sound (linear PCM of any encoding) the stage runs, in order ([StageFlow]):
 * - Media3's own trimming of the encoder's delay and padding, and its channel mapping, as the sink would have;
 * - Velvet's shaping ([SoundShapingProcessor]): the decoder's samples exactly as float, night mode, dialogue boost, a
 *   mix into fewer channels and the -1 dBFS limiter, which holds 4 ms back to look ahead and lets it out at the end;
 * - the speed (Media3's Sonic, on float), only away from normal speed;
 *
 * and hands the float to [inner], whose output opens the AudioTrack in the encoding the layout's route takes (float, or
 * the integers a direct multichannel route takes, quantized last, [RoutedOutputs]). A bitstream passed through goes
 * straight to [inner], untouched.
 *
 * Time: frame `k` out is frame `k` in, so at normal speed the inner sink's clock is the film's from the first frame
 * after a flush, and the position it reports is the film's: the look-ahead never moves the sound against the picture.
 * Away from normal speed the inner sink plays the stretched sound at its own pace, and [SpeedTimeline] maps its clock
 * back to the film's, as Media3's sink maps its own after Sonic. Before a new format, a jump in the film or the end of
 * the stream, the stage drains what it holds into the inner sink, so nothing is lost ([SoundStage], [DecodedStream]).
 */
@OptIn(UnstableApi::class)
internal class ShapingSink(
    inner: AudioSink,
    tuning: PlaybackTuning,
    mix: MixDown,
    logger: Logger,
    routes: SoundRoutes,
) : ForwardingAudioSink(inner) {
    private val stage = SoundStage(inner, tuning, mix, logger, routes)

    // Decoded sound of any encoding is taken as the inner sink takes float, so the decoders are asked for float:
    // FFmpeg's renderer, and of the device's those DeviceAudioRenderer asks (asksDecoderForFloat).
    override fun getFormatSupport(format: Format): Int = super.getFormatSupport(StagePlan.reaching(format))

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) = stage.configure(audioSinkConfig)

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean =
        stage.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)

    override fun playToEndOfStream() = stage.playToEndOfStream()

    override fun isEnded(): Boolean = super.isEnded() && !stage.holdsSound

    override fun handleDiscontinuity() = stage.handleDiscontinuity()

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long =
        stage.positionUs(super.getCurrentPositionUs(sourceEnded))

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) =
        stage.setPlaybackParameters(playbackParameters)

    override fun getPlaybackParameters(): PlaybackParameters = stage.playbackParameters

    override fun flush() {
        stage.flush()
        super.flush()
    }

    override fun reset() {
        stage.reset()
        super.reset()
    }
}
