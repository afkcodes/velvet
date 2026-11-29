package codes.afk.velvet.core.playback

import kotlin.math.sqrt

/**
 * Velvet's own mix of a surround layout into fewer channels: one row of coefficients for each channel that comes out.
 * Pure, over one frame of float samples; [SoundShaper] runs it after dialogue boost and night mode and before its
 * limiter, which keeps what a sum adds under -1 dBFS. Two mixes, both at 0 dB with ITU-R BS.775's -3 dB for what is
 * folded into a channel it shares:
 * - [stereo], Lo/Ro: the front pair as it is, the centre and each surround at -3 dB on its own side, the LFE left out.
 *   As loud as Android's own mix (which adds the LFE at -6 dB and saturates): on Sintel's 5.1 (AC-3, 888 s) it measures
 *   -16.8 LUFS against the platform's -16.2, where -3 dB would cost 3.1 LU. The limiter acts only in the loudest
 *   passages there, by more than 1 dB for 1.2% of the film and never more than 5.5 dB, where the platform's mix puts
 *   14,948 samples at full scale.
 * - [fiveOne], 7.1 into 5.1: the front, centre and LFE as they are, and each 5.1 surround the side and back surrounds
 *   of its side at -3 dB each. Android's own 7.1 to 5.1 adds them at full gain each, which can clip.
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
 * In stereo a back centre has no side, so it goes to both at half (-3 dB as a surround, split evenly between the two).
 * Other counts (10, 12 and more, with height) are not mixed here: the system mixes them.
 */
internal class Downmix private constructor(private val rows: Array<FloatArray>) {
    /** How many channels come out. */
    val outputChannels: Int = rows.size

    /** Mixes one [frame] of the layout into [into]'s first [outputChannels] samples. */
    fun mix(frame: FloatArray, into: FloatArray) {
        for (out in rows.indices) {
            val row = rows[out]
            var sum = 0f
            for (c in row.indices) sum += row[c] * frame[c]
            into[out] = sum
        }
    }

    internal companion object {
        const val STEREO = 2
        const val FIVE_ONE = 6
        const val SEVEN_ONE = 8

        /** -3 dB, 1/√2: what is folded into a channel it shares. */
        val MINUS_3_DB = (1 / sqrt(2.0)).toFloat()

        /** -6 dB: a back centre on each side of stereo. */
        const val HALF = .5f

        private const val O = 0f
        private const val I = 1f
        private val H = MINUS_3_DB

        // Left and right coefficients for each channel, in the order of the layouts above.
        private val stereoRows: Map<Int, Array<FloatArray>> =
            mapOf(
                3 to arrayOf(floatArrayOf(I, O, H), floatArrayOf(O, I, H)),
                4 to arrayOf(floatArrayOf(I, O, H, O), floatArrayOf(O, I, O, H)),
                5 to arrayOf(floatArrayOf(I, O, H, H, O), floatArrayOf(O, I, H, O, H)),
                6 to arrayOf(floatArrayOf(I, O, H, O, H, O), floatArrayOf(O, I, H, O, O, H)),
                7 to arrayOf(floatArrayOf(I, O, H, O, H, O, HALF), floatArrayOf(O, I, H, O, O, H, HALF)),
                8 to arrayOf(floatArrayOf(I, O, H, O, H, O, H, O), floatArrayOf(O, I, H, O, O, H, O, H)),
            )

        // FL FR FC LFE BL BR SL SR into FL FR FC LFE BL BR: each surround of 5.1 takes its side's back and side.
        private val fiveOneRows: Array<FloatArray> =
            arrayOf(
                floatArrayOf(I, O, O, O, O, O, O, O),
                floatArrayOf(O, I, O, O, O, O, O, O),
                floatArrayOf(O, O, I, O, O, O, O, O),
                floatArrayOf(O, O, O, I, O, O, O, O),
                floatArrayOf(O, O, O, O, H, O, H, O),
                floatArrayOf(O, O, O, O, O, H, O, H),
            )

        /** The mix of a layout of [channels] to stereo, or null for one it doesn't know (stereo, mono, height). */
        fun stereo(channels: Int): Downmix? = stereoRows[channels]?.let(::Downmix)

        /** The fold of 7.1 into 5.1, or null for any other layout. */
        fun fiveOne(channels: Int): Downmix? = if (channels == SEVEN_ONE) Downmix(fiveOneRows) else null

        /** The mix of a layout of [channels] to [target] channels (as [mixDownChannels] decides), or null for none. */
        fun of(channels: Int, target: Int?): Downmix? =
            when (target) {
                STEREO -> stereo(channels)
                FIVE_ONE -> fiveOne(channels)
                else -> null
            }
    }
}

/**
 * How many channels Velvet mixes decoded sound of [sourceChannels] down to itself, rather than hand the system more
 * channels than the output takes, or null to leave the layout as it is:
 * - [Downmix.STEREO] when the output takes two channels (or one) and [Downmix] knows the layout: Android's own mix sums
 *   the channels at full gain and saturates;
 * - [Downmix.FIVE_ONE] when the source is 7.1 and the output takes six or seven: Android folds 7.1 into 5.1 by adding
 *   the side and back surrounds at full gain, which can clip.
 *
 * Never when that would take multichannel sound from something that can use it:
 * - [passthrough]: the bitstream goes to a receiver, which decodes it with its objects and height;
 * - [deviceDolbyDecoder]: a Dolby stream the device's own decoder plays, whose renderer keeps them, as Media3's track
 *   selector trusts it to (`DefaultTrackSelector.isAudioFormatWithinAudioChannelCountConstraints`);
 * - [spatialized]: the system's spatializer renders the layout for this output, binaurally for headphones;
 * - [handedToSystem]: the profile build's listening test hands decoded multichannel to the system as it is, to hear
 *   whether the device's own downmix (a Dolby device's, say) renders it better for its speakers
 *   ([PlaybackAdjustments.handMultichannelToSystem]); a release never sets it;
 * - an output device that takes as many channels as the source ([deviceChannels]);
 * - a layout [Downmix] doesn't know, stereo and mono included.
 *
 * When the device doesn't say what it takes ([deviceChannels] null, before Android 13), a phone's output is taken as
 * stereo, which every phone's speakers and headphones are, and a [television]'s is left alone.
 */
internal fun mixDownChannels(
    sourceChannels: Int,
    deviceChannels: Int?,
    spatialized: Boolean,
    passthrough: Boolean,
    deviceDolbyDecoder: Boolean,
    television: Boolean,
    handedToSystem: Boolean = false,
): Int? {
    val device = deviceChannels ?: Downmix.STEREO.takeUnless { television }
    return when {
        passthrough || deviceDolbyDecoder || spatialized || handedToSystem || device == null -> null
        device <= Downmix.STEREO -> Downmix.STEREO.takeIf { Downmix.stereo(sourceChannels) != null }
        device in Downmix.FIVE_ONE until sourceChannels ->
            Downmix.FIVE_ONE.takeIf { Downmix.fiveOne(sourceChannels) != null }
        else -> null
    }
}
