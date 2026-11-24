package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.ContentType
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Test

class RequestUrlsTest {
    private val addon = addonUrl(host = "aio.example.net", path = "stremio/fake-uuid/ZmFrZQ")
    private val base = "https://aio.example.net/stremio/fake-uuid/ZmFrZQ"

    @Test
    fun `the manifest url is the base plus manifest json`() {
        assertEquals("$base/manifest.json", manifestUrl(addon))
    }

    @Test
    fun `a catalog without extras`() {
        assertEquals("$base/catalog/movie/top.json", catalogUrl(addon, ContentType.Movie, "top", emptyMap()))
    }

    @Test
    fun `a catalog with a search joins the extras into one path segment, url encoded`() {
        assertEquals(
            "$base/catalog/movie/top/search=dune%20part%20two.json",
            catalogUrl(addon, ContentType.Movie, "top", mapOf("search" to "dune part two")),
        )
    }

    @Test
    fun `extras keep their order and are joined with ampersands`() {
        assertEquals(
            "$base/catalog/series/top/genre=Sci-Fi&skip=100.json",
            catalogUrl(addon, ContentType.Series, "top", linkedMapOf("genre" to "Sci-Fi", "skip" to "100")),
        )
    }

    @Test
    fun `reserved characters and non ascii text in extra values are percent encoded`() {
        assertEquals(
            "$base/catalog/movie/top/search=a%26b%3Dc%2Fd%3F%23%C3%A9.json",
            catalogUrl(addon, ContentType.Movie, "top", mapOf("search" to "a&b=c/d?#é")),
        )
    }

    @Test
    fun `a literal plus and percent sign are encoded, not left to be misread`() {
        assertEquals(
            "$base/catalog/movie/top/search=c%2B%2B%20100%25.json",
            catalogUrl(addon, ContentType.Movie, "top", mapOf("search" to "c++ 100%")),
        )
    }

    @Test
    fun `a meta request`() {
        assertEquals("$base/meta/series/tt0903747.json", metaUrl(addon, ContentType.Series, "tt0903747"))
    }

    @Test
    fun `a movie stream request uses the imdb id`() {
        assertEquals("$base/stream/movie/tt1160419.json", streamUrl(addon, ContentType.Movie, "tt1160419"))
    }

    @Test
    fun `an episode stream request keeps the colons of the episode id`() {
        assertEquals("$base/stream/series/tt0903747:1:1.json", streamUrl(addon, ContentType.Series, "tt0903747:1:1"))
        assertEquals("$base/stream/series/kitsu:7442:3.json", streamUrl(addon, ContentType("series"), "kitsu:7442:3"))
    }

    @Test
    fun `a video id with a slash cannot escape its path segment`() {
        assertEquals("$base/stream/movie/a%2Fb.json", streamUrl(addon, ContentType.Movie, "a/b"))
    }

    @Test
    fun `a subtitles request carries the file details as extras`() {
        assertEquals(
            "$base/subtitles/movie/tt1160419/" +
                "videoHash=8465d5a8c8b3d6d0&videoSize=84183982080&filename=Dune%20%282021%29.mkv.json",
            subtitlesUrl(
                addon,
                ContentType.Movie,
                "tt1160419",
                linkedMapOf(
                    "videoHash" to "8465d5a8c8b3d6d0",
                    "videoSize" to "84183982080",
                    "filename" to "Dune (2021).mkv",
                ),
            ),
        )
    }

    @Test
    fun `a subtitles request without extras`() {
        assertEquals(
            "$base/subtitles/series/tt0903747:1:1.json",
            subtitlesUrl(addon, ContentType.Series, "tt0903747:1:1", emptyMap()),
        )
    }

    @Test
    fun `a configuration with pipes reaches the server as the same configuration`() {
        val config = "providers=yts,eztv|qualityfilter=cam|limit=1|torbox=00000000-0000-0000-0000-000000000000"
        val torrentio = checkNotNull(AddonUrl.parse("https://torrentio.strem.fun/$config/manifest.json"))

        val urls =
            listOf(
                streamUrl(torrentio, ContentType.Movie, "tt1160419"),
                metaUrl(torrentio, ContentType.Series, "tt0903747"),
                catalogUrl(torrentio, ContentType.Movie, "top", mapOf("skip" to "100")),
            )

        urls.forEach { url ->
            val parsed = url.toHttpUrl()
            assertEquals(config, parsed.pathSegments.first())
            assertEquals(config.replace("|", "%7C"), parsed.encodedPathSegments.first())
        }
        assertEquals(
            "https://torrentio.strem.fun/${config.replace("|", "%7C")}/stream/movie/tt1160419.json",
            streamUrl(torrentio, ContentType.Movie, "tt1160419"),
        )
    }
}
