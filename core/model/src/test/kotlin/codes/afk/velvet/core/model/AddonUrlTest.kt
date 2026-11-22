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
}
