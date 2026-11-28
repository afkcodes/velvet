package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Test

/** The encoding decoded sound leaves in: what a direct route takes for multichannel, float for the rest. */
@OptIn(UnstableApi::class)
class PcmRouteTest {
    private val float = C.ENCODING_PCM_FLOAT
    private val int16 = C.ENCODING_PCM_16BIT
    private val int24 = C.ENCODING_PCM_24BIT
    private val int32 = C.ENCODING_PCM_32BIT

    /** One row: the layout's channels, the Android version, what the output takes directly, and the route. */
    private data class Row(val case: String, val channels: Int, val sdk: Int, val direct: Set<Int>, val route: PcmRoute)

    private fun direct(encoding: Int) = PcmRoute(encoding, PcmRoute.Why.DIRECT)

    private val rows =
        listOf(
            Row(
                "stereo, even where 16-bit stereo is direct",
                2,
                35,
                setOf(int16),
                PcmRoute(float, PcmRoute.Why.FEW_CHANNELS),
            ),
            Row("mono", 1, 35, setOf(int16), PcmRoute(float, PcmRoute.Why.FEW_CHANNELS)),
            Row("stereo on Android 9", 2, 28, emptySet(), PcmRoute(float, PcmRoute.Why.FEW_CHANNELS)),
            Row("5.1 where float is direct", 6, 35, setOf(float, int16), direct(float)),
            Row("5.1 where 32- and 24-bit are direct", 6, 35, setOf(int32, int24, int16), direct(int32)),
            Row("5.1 where 24-bit and 16-bit are direct", 6, 35, setOf(int24, int16), direct(int24)),
            Row("7.1 where only 16-bit is direct", 8, 35, setOf(int16), direct(int16)),
            Row(
                "5.1 where nothing is direct: the mixer's, as float",
                6,
                35,
                emptySet(),
                PcmRoute(float, PcmRoute.Why.MIXER),
            ),
            // Android 10 and 11 have no 32- or 24-bit AudioTrack encodings to ask about.
            Row("5.1 on Android 11 where 32-bit and 16-bit are direct", 6, 30, setOf(int32, int16), direct(int16)),
            Row("5.1 on Android 10 where float is direct", 6, 29, setOf(float), direct(float)),
            Row(
                "5.1 on Android 9, which can't be asked: 16-bit, as before",
                6,
                28,
                setOf(float),
                PcmRoute(int16, PcmRoute.Why.UNASKED),
            ),
        )

    @Test
    fun `multichannel takes the first encoding a direct route takes, float when none does, and stereo float always`() {
        for (row in rows) {
            assertEquals(row.case, row.route, routeOf(row.channels, row.sdk) { it in row.direct })
        }
    }

    @Test
    fun `the routes ask about the layout's own mask and rate`() {
        val asked = mutableListOf<Triple<Int, Int, Int>>()
        val routes =
            SoundRoutes(
                { encoding, mask, rate ->
                    asked += Triple(encoding, mask, rate)
                    false
                },
                sdk = 35,
            )

        routes.routeFor(channelMask = 0xFC, sampleRate = 44_100)

        assertEquals(listOf(float, int32, int24, int16).map { Triple(it, 0xFC, 44_100) }, asked)
    }
}
