package codes.afk.velvet.core.playback

import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util

/**
 * In which encoding Velvet's decoded sound leaves for the output ([encoding], a `C.ENCODING_PCM_*`), and why ([why]).
 * The stage works in float throughout; this only says how the AudioTrack is opened ([RoutedOutputs]).
 */
internal data class PcmRoute(val encoding: Int, val why: Why) {
    enum class Why(val words: String) {
        /** Two channels or fewer: Android always mixes them, and its mixer takes float. */
        FEW_CHANNELS("to the mixer, which takes two channels as float"),

        /** The output has a direct route for the layout in this encoding: it takes the sound as it is. */
        DIRECT("direct: the output takes it as it is"),

        /** No direct route takes the layout in any encoding: the mixer has it, whatever the encoding, so float. */
        MIXER("to the mixer: no direct route takes this layout"),

        /** Before Android 10 there is no asking, so multichannel goes out as 16 bits, as Media3's sink sent it. */
        UNASKED("as before: Android 9 can't say which routes are direct"),
    }
}

/**
 * The route for decoded sound of [channels] on Android [sdk], where [takes] says whether the output has a direct route
 * for an encoding. Android's audio policy (`AudioPolicyManager::getOutputForDevices`) sends linear PCM of two channels
 * or fewer to its mixer, and looks first for a direct output for more: on a TV whose HDMI takes 16-bit 5.1 directly but
 * not float, float would go to a mixer that may be stereo and be mixed down there. So for more than two channels the
 * first encoding a direct route takes wins: float, then 32- and 24-bit (Android 12 and later), then 16-bit; with none,
 * the mixer has it anyway, so float.
 */
internal fun routeOf(channels: Int, sdk: Int, takes: (Int) -> Boolean): PcmRoute =
    when {
        channels <= Downmix.STEREO -> PcmRoute(C.ENCODING_PCM_FLOAT, PcmRoute.Why.FEW_CHANNELS)
        sdk < Build.VERSION_CODES.Q -> PcmRoute(C.ENCODING_PCM_16BIT, PcmRoute.Why.UNASKED)
        else ->
            directCandidates(sdk).firstOrNull(takes)?.let { PcmRoute(it, PcmRoute.Why.DIRECT) }
                ?: PcmRoute(C.ENCODING_PCM_FLOAT, PcmRoute.Why.MIXER)
    }

private fun directCandidates(sdk: Int): List<Int> =
    if (sdk >= Build.VERSION_CODES.S) {
        listOf(C.ENCODING_PCM_FLOAT, C.ENCODING_PCM_32BIT, C.ENCODING_PCM_24BIT, C.ENCODING_PCM_16BIT)
    } else {
        listOf(C.ENCODING_PCM_FLOAT, C.ENCODING_PCM_16BIT)
    }

/**
 * The channel mask of what the stage hands the inner sink for decoded [format] in [outputChannels]: the decoder's own
 * mask while the layout is the decoder's, else Android's mask for the count, as Media3 opens the output with it
 * (`Util.getAudioTrackChannelConfig`).
 */
@OptIn(UnstableApi::class)
internal fun stageChannelMask(format: Format, outputChannels: Int): Int =
    if (outputChannels == format.channelCount && format.channelMask != Format.NO_VALUE) {
        format.channelMask
    } else {
        Util.getAudioTrackChannelConfig(outputChannels)
    }

/** Whether the output has a direct route for PCM of `encoding` in `channelMask` at `sampleRate`. */
internal fun interface DirectRoutes {
    fun takes(encoding: Int, channelMask: Int, sampleRate: Int): Boolean
}

/** [DirectRoutes] from the system, for Velvet's audio attributes ([PlaybackAudio]). One call to the audio service. */
internal object SystemDirectRoutes : DirectRoutes {
    override fun takes(encoding: Int, channelMask: Int, sampleRate: Int): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            isDirectPlaybackSupported(
                AudioFormat.Builder()
                    .setEncoding(encoding)
                    .setChannelMask(channelMask)
                    .setSampleRate(sampleRate)
                    .build()
            )

    // Android 13 adds AudioManager.getDirectPlaybackSupport for the same question; this one answers it from Android
    // 10 on, the same way (the audio policy's isDirectOutputSupported), so one call serves every version.
    @Suppress("DEPRECATION")
    private fun isDirectPlaybackSupported(format: AudioFormat): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            AudioTrack.isDirectPlaybackSupported(format, PlaybackAudio.attributes.platformAudioAttributes)
}

/**
 * Chooses the route of decoded sound ([routeOf]) from what the output takes now ([direct]), for the stage's log, for
 * [MixFollowingSink], which follows it while a film plays, and for [RoutedOutputs], which opens the output with it; and
 * keeps the route the output was last opened with ([opened]), which the stats read.
 */
internal class SoundRoutes(
    private val direct: DirectRoutes = SystemDirectRoutes,
    private val sdk: Int = Build.VERSION.SDK_INT,
) {
    /** The route the output was last opened with for decoded sound; null for a bitstream or before any. */
    @Volatile var opened: PcmRoute? = null

    /** The route for decoded sound in [channelMask] at [sampleRate]. */
    fun routeFor(channelMask: Int, sampleRate: Int): PcmRoute =
        routeOf(Integer.bitCount(channelMask), sdk) { direct.takes(it, channelMask, sampleRate) }
}
