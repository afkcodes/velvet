package codes.afk.velvet.core.playback

import kotlin.math.sqrt

/**
 * Velvet's own mix of a surround layout down to stereo: ITU-R BS.775's Lo/Ro, the front pair as it is, the centre and
 * each surround at -3 dB on its own side, the LFE left out. Pure, over one frame of float samples; [SoundShaper] runs
 * it after dialogue boost and night mode and before its limiter, which keeps what the sum adds under -1 dBFS.
 *
 * Its gain is 0 dB, so the mix is as loud as Android's own (which adds the LFE at -6 dB and saturates): on Sintel's 5.1
 * (AC-3, 888 s) it measures -16.8 LUFS against the platform's -16.2, where -3 dB would cost 3.1 LU. The limiter acts
 * only in the loudest passages there, by more than 1 dB for 1.2% of the film and never more than 5.5 dB, where the
 * platform's mix puts 14,948 samples at full scale.
 *
 * A layout is known by its channel count alone, in the order Android interleaves it: the bits of the `AudioFormat` mask
 * Media3 opens the output with for that count (`Util.getAudioTrackChannelConfig`), lowest bit first:
 * - 3: `CHANNEL_OUT_STEREO | CHANNEL_OUT_FRONT_CENTER`, FL FR FC;
 * - 4: `CHANNEL_OUT_QUAD`, FL FR BL BR;
 * - 5: `CHANNEL_OUT_QUAD | CHANNEL_OUT_FRONT_CENTER`, FL FR FC BL BR;
 * - 6: `CHANNEL_OUT_5POINT1`, FL FR FC LFE BL BR (a 5.1 with side surrounds puts them in the same places);
 * - 7: `CHANNEL_OUT_5POINT1 | CHANNEL_OUT_BACK_CENTER`, FL FR FC LFE BL BR BC;
 * - 8: `CHANNEL_OUT_7POINT1_SURROUND`, FL FR FC LFE BL BR SL SR.
 *
 * A back centre has no side, so it goes to both at half (-3 dB as a surround, split evenly between the two). Other
 * counts (10, 12 and more, with height) are not mixed here: the system mixes them.
 */
internal class StereoDownmix private constructor(private val left: FloatArray, private val right: FloatArray) {
    /** Mixes one [frame] of the layout into [into]'s first two samples, left and right. */
    fun mix(frame: FloatArray, into: FloatArray) {
        var l = 0f
        var r = 0f
        for (c in left.indices) {
            l += left[c] * frame[c]
            r += right[c] * frame[c]
        }
        into[0] = l
        into[1] = r
    }

    internal companion object {
        const val STEREO = 2

        /** -3 dB, 1/√2: the centre and each surround, on its side. */
        val MINUS_3_DB = (1 / sqrt(2.0)).toFloat()

        /** -6 dB: a back centre on each side. */
        const val HALF = .5f

        private const val O = 0f
        private const val I = 1f
        private val H = MINUS_3_DB

        // Left and right coefficients for each channel, in the order of the layouts above.
        private val tables: Map<Int, Pair<FloatArray, FloatArray>> =
            mapOf(
                3 to (floatArrayOf(I, O, H) to floatArrayOf(O, I, H)),
                4 to (floatArrayOf(I, O, H, O) to floatArrayOf(O, I, O, H)),
                5 to (floatArrayOf(I, O, H, H, O) to floatArrayOf(O, I, H, O, H)),
                6 to (floatArrayOf(I, O, H, O, H, O) to floatArrayOf(O, I, H, O, O, H)),
                7 to (floatArrayOf(I, O, H, O, H, O, HALF) to floatArrayOf(O, I, H, O, O, H, HALF)),
                8 to (floatArrayOf(I, O, H, O, H, O, H, O) to floatArrayOf(O, I, H, O, O, H, O, H)),
            )

        /** The mix for a layout of [channels], or null for one it doesn't know (stereo, mono, and height layouts). */
        fun of(channels: Int): StereoDownmix? = tables[channels]?.let { (l, r) -> StereoDownmix(l, r) }

        /** Whether a layout of [channels] is one this mixes down. */
        fun knows(channels: Int): Boolean = channels in tables
    }
}

/**
 * Whether Velvet mixes decoded sound of [sourceChannels] down to stereo itself, rather than hand the system more
 * channels than the output takes (Android's own mix sums them at full gain and saturates). Never when that would take
 * multichannel sound from something that can use it:
 * - [passthrough]: the bitstream goes to a receiver, which decodes it with its objects and height;
 * - [deviceDolbyDecoder]: a Dolby stream the device's own decoder plays, whose renderer keeps them, as Media3's track
 *   selector trusts it to (`DefaultTrackSelector.isAudioFormatWithinAudioChannelCountConstraints`);
 * - [spatialized]: the system's spatializer renders the layout for this output, binaurally for headphones;
 * - an output device that takes more than two channels ([deviceChannels]): as many as the source, or the system folds
 *   7.1 into its 5.1;
 * - a layout [StereoDownmix] doesn't know, stereo and mono included.
 *
 * When the device doesn't say what it takes ([deviceChannels] null, before Android 13), a phone's output is taken as
 * stereo, which every phone's speakers and headphones are, and a [television]'s is left alone.
 */
internal fun mixesToStereo(
    sourceChannels: Int,
    deviceChannels: Int?,
    spatialized: Boolean,
    passthrough: Boolean,
    deviceDolbyDecoder: Boolean,
    television: Boolean,
): Boolean {
    val keptWhole = passthrough || deviceDolbyDecoder || spatialized
    val device = deviceChannels ?: StereoDownmix.STEREO.takeUnless { television }
    return !keptWhole && StereoDownmix.knows(sourceChannels) && device != null && device <= StereoDownmix.STEREO
}
