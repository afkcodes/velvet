package codes.afk.velvet.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AddonUrlMaskTest {
    private val bullets = "\u2022".repeat(9)

    private fun masked(raw: String) = checkNotNull(AddonUrl.parse(raw)).masked()

    @Test
    fun `a link shows its scheme, the first label of its host, bullets and the manifest name`() {
        assertEquals(
            "https://aio.$bullets/manifest.json",
            masked("https://aio.example.net/fake-uuid/abc/manifest.json"),
        )
    }

    @Test
    fun `nothing of the path, the rest of the host or the port is shown`() {
        val shown = masked("https://aio.example.net:7000/stremio/fake-uuid-1234/ZmFrZQ/manifest.json")

        assertFalse(shown.contains("example"))
        assertFalse(shown.contains("7000"))
        assertFalse(shown.contains("fake-uuid"))
    }

    @Test
    fun `the length of the host does not change the bullets`() {
        assertEquals(
            masked("https://a.example.net/x/manifest.json").substringAfter('.'),
            masked("https://a.much-longer-host-name.example.net/x/manifest.json").substringAfter('.'),
        )
    }

    @Test
    fun `a host that names the owner's network shows no label at all`() {
        assertEquals("http://$bullets/manifest.json", masked("http://192.168.1.5:7000/x/manifest.json"))
        assertEquals("https://$bullets/manifest.json", masked("https://home-server.tail1234.ts.net/x/manifest.json"))
        assertEquals("http://$bullets/manifest.json", masked("http://homeserver/x/manifest.json"))
    }

    @Test
    fun `the stremio form is masked like any other`() {
        assertEquals("https://aio.$bullets/manifest.json", masked("stremio://aio.example.net/x/manifest.json"))
    }
}
