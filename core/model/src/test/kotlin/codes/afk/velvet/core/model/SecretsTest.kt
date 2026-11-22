package codes.afk.velvet.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hosts can be secret too (a Tailscale name identifies the owner's network), so nothing prints one. */
class SecretsTest {
    @Test
    fun `a playable url prints nothing about where it points`() {
        val source = StreamSource.Url("https://cdn.example.org/dl/fake-token-9f3/Movie.mkv?sig=fake-sig")

        assertEquals("StreamSource.Url(redacted)", source.toString())
    }

    @Test
    fun `an external url prints nothing about where it points`() {
        val source = StreamSource.External("https://www.example.org/watch/fake-token")

        assertEquals("StreamSource.External(redacted)", source.toString())
    }

    @Test
    fun `aiostreams credentials print nothing`() {
        val account = AiostreamsAccount("https://box.fake-tailnet.ts.net", "fake-uuid-1234", "fake-password")

        assertEquals("AiostreamsAccount(redacted)", account.toString())
    }

    @Test
    fun `aiostreams accounts compare by value`() {
        val a = AiostreamsAccount("https://aio.example.net", "u", "p")

        assertEquals(a, AiostreamsAccount("https://aio.example.net", "u", "p"))
        assertEquals(a.hashCode(), AiostreamsAccount("https://aio.example.net", "u", "p").hashCode())
    }

    @Test
    fun `stream hints print header names but never their values`() {
        val hints =
            StreamHints(
                bingeGroup = null,
                filename = null,
                videoSize = null,
                videoHash = null,
                requestHeaders = mapOf("Authorization" to "Bearer fake-secret", "Cookie" to "sid=fake-cookie"),
                responseHeaders = mapOf("X-Token" to "fake-response-secret"),
                countryWhitelist = emptyList(),
            )
        val stream = Stream(StreamSource.Url("https://cdn.example.org/a.mkv"), null, null, emptyList(), hints)

        val text = stream.toString()

        assertTrue(text, text.contains("Authorization") && text.contains("Cookie") && text.contains("X-Token"))
        listOf("fake-secret", "fake-cookie", "fake-response-secret").forEach { assertFalse(text, text.contains(it)) }
    }
}
