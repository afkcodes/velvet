package codes.afk.velvet.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Velvet's mix down to stereo: the coefficients of each layout, and when it mixes at all. */
class StereoDownmixTest {
    private val h = StereoDownmix.MINUS_3_DB

    /** Each channel's (left, right) weight, found by sending a unit sample down that channel alone. */
    private fun weights(channels: Int): List<Pair<Float, Float>> {
        val mix = checkNotNull(StereoDownmix.of(channels))
        val out = FloatArray(2)
        return (0 until channels).map { channel ->
            mix.mix(FloatArray(channels) { if (it == channel) 1f else 0f }, out)
            out[0] to out[1]
        }
    }

    @Test
    fun `each layout is mixed as ITU-R BS_775's Lo and Ro, in Android's channel order`() {
        val fl = 1f to 0f
        val fr = 0f to 1f
        val centre = h to h
        val lfe = 0f to 0f
        val leftSurround = h to 0f
        val rightSurround = 0f to h
        val expected =
            mapOf(
                // FL FR FC
                3 to listOf(fl, fr, centre),
                // FL FR BL BR: quad's surrounds on their sides, at -3 dB
                4 to listOf(fl, fr, leftSurround, rightSurround),
                // FL FR FC BL BR
                5 to listOf(fl, fr, centre, leftSurround, rightSurround),
                // FL FR FC LFE BL BR: the LFE left out
                6 to listOf(fl, fr, centre, lfe, leftSurround, rightSurround),
                // FL FR FC LFE BL BR BC: the back centre on both sides at half
                7 to listOf(fl, fr, centre, lfe, leftSurround, rightSurround, .5f to .5f),
                // FL FR FC LFE BL BR SL SR: back and side surrounds each at -3 dB on their side
                8 to listOf(fl, fr, centre, lfe, leftSurround, rightSurround, leftSurround, rightSurround),
            )

        for ((channels, weights) in expected) assertEquals("$channels channels", weights, weights(channels))
    }

    @Test
    fun `stereo, mono and layouts with height are not Velvet's to mix`() {
        for (channels in listOf(1, 2, 9, 10, 12, 16, 24)) assertNull("$channels channels", StereoDownmix.of(channels))
    }

    /** One row of the decision: what goes in, and whether Velvet mixes down. */
    private data class Row(
        val case: String,
        val source: Int,
        val device: Int?,
        val spatialized: Boolean = false,
        val passthrough: Boolean = false,
        val deviceDolby: Boolean = false,
        val television: Boolean = false,
        val mixes: Boolean,
    )

    // Every case the decision knows, from the owner's question: "what if my headphones support 5.1, 7.1, Atmos?"
    private val rows =
        listOf(
            Row("5.1 on a phone's speakers", source = 6, device = 2, mixes = true),
            Row("7.1 on wired or Bluetooth headphones", source = 8, device = 2, mixes = true),
            Row("5.0 on stereo", source = 5, device = 2, mixes = true),
            Row("a mono device: stereo, which the system takes on", source = 6, device = 1, mixes = true),
            Row("a phone before Android 13, which doesn't say", source = 6, device = null, mixes = true),
            Row("a TV before Android 13", source = 6, device = null, television = true, mixes = false),
            Row("a TV whose HDMI takes stereo only", source = 6, device = 2, television = true, mixes = true),
            // Spatial audio: the system renders the layout binaurally, head tracking and all.
            Row("5.1 the spatializer renders", source = 6, device = 2, spatialized = true, mixes = false),
            Row("7.1 the spatializer renders", source = 8, device = 2, spatialized = true, mixes = false),
            // Multichannel headsets and receivers take the channels themselves.
            Row("a USB 7.1 headset playing 7.1", source = 8, device = 8, mixes = false),
            Row("a USB 7.1 headset playing 5.1", source = 6, device = 8, mixes = false),
            Row("a 5.1 headset playing 5.1", source = 6, device = 6, mixes = false),
            Row("7.1 on 5.1: the system folds it", source = 8, device = 6, mixes = false),
            // Atmos: whatever keeps its objects and height is left to do so.
            Row("Atmos passed through", source = 8, device = 2, passthrough = true, mixes = false),
            Row("Atmos the device's Dolby decoder plays", source = 8, device = 2, deviceDolby = true, mixes = false),
            Row("Atmos's 7.1 bed from FFmpeg", source = 8, device = 2, mixes = true),
            // Nothing to mix.
            Row("stereo", source = 2, device = 2, mixes = false),
            Row("mono", source = 1, device = 2, mixes = false),
            Row("a layout with height", source = 12, device = 2, mixes = false),
        )

    @Test
    fun `Velvet mixes down only when nothing else can use the channels`() {
        for (row in rows) {
            val mixes =
                mixesToStereo(row.source, row.device, row.spatialized, row.passthrough, row.deviceDolby, row.television)
            assertEquals(row.case, row.mixes, mixes)
        }
    }
}
