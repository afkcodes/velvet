package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a release's stated size does to its place: too small goes last of all, and a size stated before none stated. */
class StatedSizeRankingTest {
    private val torrentio = addon("torrentio")
    private val plain = addon("plain")
    private val hints = StreamHints(null, null, null, null, emptyMap(), emptyMap(), emptyList())
    private val tv = FakeDevice(screenLines = Resolution.Uhd.height)

    private fun release(name: String, size: String? = null) =
        Stream(
            StreamSource.Url("https://cdn.example.net/${name.hashCode()}.mkv"),
            name,
            size?.let { "💾 $it" },
            emptyList(),
            hints,
        )

    private fun ranked(
        vararg streams: Stream,
        runtime: Duration? = 2.hours,
        speedMbps: Long? = null,
        quality: PreferredQuality = PreferredQuality.Best,
        device: PlaybackCapabilities = PlaysEverything,
        titleLanguage: String? = null,
    ): List<String?> =
        rankReleases(
                listOf(AddonResponse(torrentio, Outcome.Success(streams.toList()))),
                emptyList(),
                Viewing(quality, emptyList(), speedMbps?.let { it * 1_000_000 }, runtime, titleLanguage),
                device,
            )
            .map { it.stream.name }

    @Test
    fun `a size no film of that runtime can have goes last of all, behind the ones not cached`() {
        assertEquals(
            listOf("[RD+] 1080p", "[RD download] 4K", "[RD+] 4K sample"),
            ranked(
                release("[RD+] 4K sample", "20 MB"),
                release("[RD download] 4K", "30 GB"),
                release("[RD+] 1080p", "8 GB"),
            ),
        )
    }

    @Test
    fun `the smallest real encodes are not too small`() {
        assertFalse(isTooSmallFor(2.hours, 100_000_000))
        assertFalse(isTooSmallFor(109.minutes, 363_160_000))
        assertFalse(isTooSmallFor(24.minutes, 25_000_000))
        assertTrue(isTooSmallFor(2.hours, 50_000_000))
        assertTrue(isTooSmallFor(45.minutes, 10_000_000))
    }

    @Test
    fun `a size is judged only when the size and the runtime are known, and never for being too large`() {
        assertFalse(isTooSmallFor(null, 1_000))
        assertFalse(isTooSmallFor(2.hours, null))
        assertFalse(isTooSmallFor(45.minutes, 500_000_000_000))
        val listed = arrayOf(release("[RD+] 4K", "20 MB"), release("[RD+] 1080p", "8 GB"))
        assertEquals(listOf("[RD+] 4K", "[RD+] 1080p"), ranked(*listed, runtime = null))
    }

    @Test
    fun `when every size is too small the first still is the pick`() {
        assertEquals(listOf("[RD+] A", "[RD+] B"), ranked(release("[RD+] A", "9 MB"), release("[RD+] B", "9 MB")))
    }

    @Test
    fun `a release that states a size comes before one that states none`() {
        assertEquals(
            listOf("[RD+] 1080p", "[RD+] 720p", "[RD+] 4K"),
            ranked(release("[RD+] 4K"), release("[RD+] 1080p", "8 GB"), release("[RD+] 720p", "2 GB")),
        )
    }

    @Test
    fun `a stated size comes before the preferred quality and the title's language`() {
        assertEquals(
            listOf("[RD+] 1080p", "[RD+] 4K Hindi"),
            ranked(
                release("[RD+] 4K Hindi"),
                release("[RD+] 1080p", "8 GB"),
                quality = PreferredQuality.Uhd,
                titleLanguage = "hin",
            ),
        )
    }

    @Test
    fun `a stated size never comes before readiness, nor before playing here`() {
        assertEquals(
            listOf("[RD+] 720p", "Unsigned 1080p", "[RD download] 4K"),
            ranked(release("[RD download] 4K", "30 GB"), release("Unsigned 1080p", "8 GB"), release("[RD+] 720p")),
        )
        // No decoder here takes 8K.
        assertEquals(
            listOf("[RD+] 720p", "[RD+] 4320p HEVC"),
            ranked(release("[RD+] 4320p HEVC", "90 GB"), release("[RD+] 720p"), device = tv),
        )
    }

    @Test
    fun `releases that all state no size keep their order`() {
        assertEquals(listOf("[RD+] 720p", "[RD+] 4K"), ranked(release("[RD+] 720p"), release("[RD+] 4K")))
    }

    @Test
    fun `speed never puts a release that states no size before one that does`() {
        // The remux needs 133 Mb/s: at 25 Mb/s only the 1080p fits. The 4K that says no size has no known bitrate.
        val order =
            ranked(
                release("[RD+] 2160p REMUX", "120 GB"),
                release("[RD+] 2160p WEB"),
                release("[RD+] 1080p BluRay", "9 GB"),
                device = tv,
                speedMbps = 25,
            )

        assertEquals(listOf("[RD+] 1080p BluRay", "[RD+] 2160p REMUX", "[RD+] 2160p WEB"), order)
    }

    @Test
    fun `speed never lifts a release too small to be the film`() {
        val order =
            ranked(
                release("[RD+] 2160p REMUX", "120 GB"),
                release("[RD+] 2160p sample", "20 MB"),
                device = tv,
                speedMbps = 25,
            )

        assertEquals(listOf("[RD+] 2160p REMUX", "[RD+] 2160p sample"), order)
    }

    @Test
    fun `the player never steps down to a release too small to be the film, nor to one left out`() {
        val remux = release("[RD+] 2160p REMUX", "120 GB")
        val sample = release("[RD+] 1080p sample", "20 MB")
        val web = release("[RD+] 1080p WEB", "9 GB")
        val smaller = release("[RD+] 720p WEB", "3 GB")
        val playing = releaseOf(plain, 0, remux, null, 2.hours)
        fun lighter(without: (Release) -> Boolean) =
            lighterRelease(
                    PlayingRelease(playing, checkNotNull(playing.bitrateBps)),
                    listOf(AddonResponse(torrentio, Outcome.Success(listOf(remux, sample, web, smaller)))),
                    emptyList(),
                    Viewing(speedBps = 25_000_000, runtime = 2.hours),
                    tv,
                    without,
                )
                ?.stream

        assertEquals(web, lighter { false })
        assertEquals(smaller, lighter { it.stream == web })
    }
}
