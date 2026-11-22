package codes.afk.velvet.core.network

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Test

class RedactionTest {
    @Test
    fun `keeps the host and drops the configuration path`() {
        val url = "https://aio.example.net/stremio/fake-uuid/ZmFrZQ/manifest.json".toHttpUrl()

        assertEquals("aio.example.net", redact(url))
    }

    @Test
    fun `drops the query, fragment and credentials`() {
        val url = "https://user:fake-pass@aio.example.net:8443/a/b?token=fake-token#frag".toHttpUrl()

        assertEquals("aio.example.net", redact(url))
    }

    @Test
    fun `a tailscale name is replaced, because it identifies the owner's network`() {
        val url = "https://box.fake-tailnet.ts.net/stremio/fake-uuid/manifest.json".toHttpUrl()

        assertEquals("tailnet", redact(url))
    }

    @Test
    fun `addresses inside the tailscale range are replaced`() {
        listOf("100.64.0.0", "100.101.102.103", "100.127.255.255").forEach {
            assertEquals(it, "tailnet", redact("http://$it:8080/x".toHttpUrl()))
        }
    }

    @Test
    fun `addresses just outside the tailscale range are ordinary hosts`() {
        listOf("100.63.255.255", "100.128.0.1", "101.64.0.1", "10.64.0.1").forEach {
            assertEquals(it, redact("http://$it/x".toHttpUrl()))
        }
    }

    @Test
    fun `a host that only mentions ts net is an ordinary host`() {
        assertEquals("ts.net.example.org", redact("https://ts.net.example.org/".toHttpUrl()))
    }
}
