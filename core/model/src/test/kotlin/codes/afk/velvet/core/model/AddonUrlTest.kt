package codes.afk.velvet.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AddonUrlTest {
    private val secretPath = "stremio/fake-uuid-1234/ZmFrZS1jb25maWc"
    private val manifest = "https://aio.example.net/$secretPath/manifest.json"

    @Test
    fun `parses a manifest url into a base and a host`() {
        val url = AddonUrl.parse(manifest)

        assertNotNull(url)
        assertEquals("aio.example.net", url!!.host)
        assertEquals("https://aio.example.net/$secretPath", url.reveal())
    }

    @Test
    fun `toString prints nothing about the address`() {
        val url = AddonUrl.parse(manifest)!!

        assertEquals("AddonUrl(redacted)", url.toString())
    }

    @Test
    fun `a query string or fragment never survives`() {
        val url = AddonUrl.parse("$manifest?token=fake-token#frag")

        assertEquals("https://aio.example.net/$secretPath", url!!.reveal())
    }

    @Test
    fun `accepts the stremio scheme that add-on pages hand out`() {
        val url = AddonUrl.parse("stremio://aio.example.net/$secretPath/manifest.json")

        assertEquals("https://aio.example.net/$secretPath", url!!.reveal())
    }

    @Test
    fun `a root manifest has a base without a trailing slash`() {
        val url = AddonUrl.parse("https://v3-cinemeta.strem.io/manifest.json")

        assertEquals("https://v3-cinemeta.strem.io", url!!.reveal())
    }

    @Test
    fun `keeps an explicit port`() {
        val url = AddonUrl.parse("http://192.168.1.20:7000/manifest.json")

        assertEquals("http://192.168.1.20:7000", url!!.reveal())
        assertEquals("192.168.1.20", url.host)
    }

    @Test
    fun `rejects anything that is not an http manifest url`() {
        assertNull(AddonUrl.parse(""))
        assertNull(AddonUrl.parse("not a url"))
        assertNull(AddonUrl.parse("ftp://example.net/manifest.json"))
        assertNull(AddonUrl.parse("https://example.net/catalog/movie/top.json"))
        assertNull(AddonUrl.parse("https:///manifest.json"))
    }

    @Test
    fun `urls with the same base are equal`() {
        assertEquals(AddonUrl.parse(manifest), AddonUrl.parse("$manifest?x=1"))
        assertEquals(AddonUrl.parse(manifest).hashCode(), AddonUrl.parse(manifest).hashCode())
    }

    private val torrentioConfig =
        "providers=yts,eztv|qualityfilter=threed,480p,scr,cam|limit=1|torbox=00000000-0000-0000-0000-000000000000"

    @Test
    fun `a link with pipes in the path parses and keeps its configuration`() {
        val url = AddonUrl.parse("https://torrentio.strem.fun/$torrentioConfig/manifest.json")

        assertNotNull(url)
        assertEquals("torrentio.strem.fun", url!!.host)
        assertEquals("https://torrentio.strem.fun/${torrentioConfig.replace("|", "%7C")}", url.reveal())
    }

    @Test
    fun `the stremio form of a link with pipes parses to the same base`() {
        val https = AddonUrl.parse("https://torrentio.strem.fun/$torrentioConfig/manifest.json")

        assertEquals(https, AddonUrl.parse("stremio://torrentio.strem.fun/$torrentioConfig/manifest.json"))
    }

    @Test
    fun `characters illegal in a path are percent-encoded`() {
        val url = AddonUrl.parse("https://h.example.net/a b\"c<d>e^f`g{h}i\\j|k/manifest.json")

        assertEquals("https://h.example.net/a%20b%22c%3Cd%3Ee%5Ef%60g%7Bh%7Di%5Cj%7Ck", url!!.reveal())
    }

    @Test
    fun `an existing escape is never encoded twice`() {
        val encoded = AddonUrl.parse("https://h.example.net/a%7Cb%20c/manifest.json")
        val mixed = AddonUrl.parse("https://h.example.net/a%7Cb|c/manifest.json")

        assertEquals("https://h.example.net/a%7Cb%20c", encoded!!.reveal())
        assertEquals("https://h.example.net/a%7Cb%7Cc", mixed!!.reveal())
    }

    @Test
    fun `parsing a revealed base again gives the same address`() {
        val url = AddonUrl.parse("https://torrentio.strem.fun/$torrentioConfig/manifest.json")!!

        assertEquals(url, AddonUrl.parse(url.reveal() + "/manifest.json"))
    }

    @Test
    fun `masked and toString of a link with pipes reveal nothing`() {
        val url = AddonUrl.parse("https://torrentio.strem.fun/$torrentioConfig/manifest.json")!!

        assertEquals("https://torrentio.•••••••••/manifest.json", url.masked())
        assertEquals("AddonUrl(redacted)", url.toString())
    }
}
