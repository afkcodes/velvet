package codes.afk.velvet.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Velvet's mixes, to stereo and 7.1 into 5.1: the coefficients of each layout, and when it mixes at all. */
class DownmixTest {
    private val h = Downmix.MINUS_3_DB

    /**
     * Each channel's weight in every channel that comes out, found by sending a unit sample down that channel alone.
     */
    private fun weightsOf(mix: Downmix, channels: Int): List<List<Float>> {
        val out = FloatArray(mix.outputChannels)
        return (0 until channels).map { channel ->
            mix.mix(FloatArray(channels) { if (it == channel) 1f else 0f }, out)
            out.toList()
        }
    }

    /** Each channel's (left, right) weight in the stereo mix. */
    private fun weights(channels: Int): List<Pair<Float, Float>> =
        weightsOf(checkNotNull(Downmix.stereo(channels)), channels).map { it[0] to it[1] }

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
        for (channels in listOf(1, 2, 9, 10, 12, 16, 24)) assertNull("$channels channels", Downmix.stereo(channels))
    }

    @Test
    fun `7_1 folds into 5_1 with each surround its side and back at -3 dB, in Android's channel order`() {
        // FL FR FC LFE BL BR SL SR into FL FR FC LFE BL BR.
        val expected =
            listOf(
                listOf(1f, 0f, 0f, 0f, 0f, 0f),
                listOf(0f, 1f, 0f, 0f, 0f, 0f),
                listOf(0f, 0f, 1f, 0f, 0f, 0f),
                listOf(0f, 0f, 0f, 1f, 0f, 0f),
                listOf(0f, 0f, 0f, 0f, h, 0f),
                listOf(0f, 0f, 0f, 0f, 0f, h),
                listOf(0f, 0f, 0f, 0f, h, 0f),
                listOf(0f, 0f, 0f, 0f, 0f, h),
            )

        assertEquals(expected, weightsOf(checkNotNull(Downmix.fiveOne(8)), 8))
        for (channels in listOf(2, 6, 7, 10, 12)) assertNull("$channels channels", Downmix.fiveOne(channels))
    }

    /** One row of the decision: what goes in, and what Velvet mixes it down to (null: nothing). */
    private data class Row(
        val case: String,
        val source: Int,
        val device: Int?,
        val spatialized: Boolean = false,
        val passthrough: Boolean = false,
        val deviceDolby: Boolean = false,
        val television: Boolean = false,
        val handedToSystem: Boolean = false,
        val mixes: Int?,
    )

    private val stereo = Downmix.STEREO
    private val fiveOne = Downmix.FIVE_ONE

    // Every case the decision knows, from the owner's question: "what if my headphones support 5.1, 7.1, Atmos?"
    private val rows =
        listOf(
            Row("5.1 on a phone's speakers", source = 6, device = 2, mixes = stereo),
            Row("7.1 on wired or Bluetooth headphones", source = 8, device = 2, mixes = stereo),
            Row("5.0 on stereo", source = 5, device = 2, mixes = stereo),
            Row("a mono device: stereo, which the system takes on", source = 6, device = 1, mixes = stereo),
            Row("a phone before Android 13, which doesn't say", source = 6, device = null, mixes = stereo),
            Row("a TV before Android 13", source = 6, device = null, television = true, mixes = null),
            Row("7.1 on a TV before Android 13", source = 8, device = null, television = true, mixes = null),
            Row("a TV whose HDMI takes stereo only", source = 6, device = 2, television = true, mixes = stereo),
            // Spatial audio: the system renders the layout binaurally, head tracking and all.
            Row("5.1 the spatializer renders", source = 6, device = 2, spatialized = true, mixes = null),
            Row("7.1 the spatializer renders", source = 8, device = 2, spatialized = true, mixes = null),
            // Multichannel headsets and receivers take the channels themselves.
            Row("a USB 7.1 headset playing 7.1", source = 8, device = 8, mixes = null),
            Row("a USB 7.1 headset playing 5.1", source = 6, device = 8, mixes = null),
            Row("a 5.1 headset playing 5.1", source = 6, device = 6, mixes = null),
            // 7.1 on 5.1: Android's fold adds side and back at full gain, so Velvet folds it.
            Row("7.1 on a 5.1 receiver or headset", source = 8, device = 6, mixes = fiveOne),
            Row("7.1 on a 5.1 receiver of a TV", source = 8, device = 6, television = true, mixes = fiveOne),
            Row("7.1 on 5.1, spatialized", source = 8, device = 6, spatialized = true, mixes = null),
            Row(
                "7.1 TrueHD the device's Dolby decoder plays on 5.1",
                source = 8,
                device = 6,
                deviceDolby = true,
                mixes = null,
            ),
            Row("6.1 on 5.1: the system's", source = 7, device = 6, mixes = null),
            Row("7.1 on quad: the system's", source = 8, device = 4, mixes = null),
            // Atmos: whatever keeps its objects and height is left to do so.
            Row("Atmos passed through", source = 8, device = 2, passthrough = true, mixes = null),
            Row("Atmos passed through to 5.1", source = 8, device = 6, passthrough = true, mixes = null),
            Row("Atmos the device's Dolby decoder plays", source = 8, device = 2, deviceDolby = true, mixes = null),
            Row("Atmos's 7.1 bed from FFmpeg", source = 8, device = 2, mixes = stereo),
            // Nothing to mix.
            Row("stereo", source = 2, device = 2, mixes = null),
            Row("mono", source = 1, device = 2, mixes = null),
            Row("a layout with height", source = 12, device = 2, mixes = null),
            Row("a layout with height on 5.1", source = 12, device = 6, mixes = null),
            // The profile build's listening test: decoded multichannel to the system, as for the device's Dolby
            // decoder.
            Row(
                "7.1 handed to the system on a phone's speakers",
                source = 8,
                device = 2,
                handedToSystem = true,
                mixes = null,
            ),
            Row("5.1 handed to the system on headphones", source = 6, device = 2, handedToSystem = true, mixes = null),
            Row(
                "7.1 handed to the system on a 5.1 receiver",
                source = 8,
                device = 6,
                handedToSystem = true,
                mixes = null,
            ),
            Row(
                "handed to the system before Android 13",
                source = 6,
                device = null,
                handedToSystem = true,
                mixes = null,
            ),
        )

    @Test
    fun `Velvet mixes down only when nothing else can use the channels`() {
        for (row in rows) {
            val mixes =
                mixDownChannels(
                    row.source,
                    row.device,
                    row.spatialized,
                    row.passthrough,
                    row.deviceDolby,
                    row.television,
                    row.handedToSystem,
                )
            assertEquals(row.case, row.mixes, mixes)
        }
    }
}
