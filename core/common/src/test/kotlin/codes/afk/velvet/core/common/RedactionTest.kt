package codes.afk.velvet.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** The one rule for a host in a log line: a Tailscale host never appears, as it identifies the owner's network. */
class RedactionTest {
    @Test
    fun `a tailscale name is tailnet`() {
        assertEquals("tailnet", redactedHost("box.fake-tailnet.ts.net"))
    }

    @Test
    fun `addresses inside the tailscale range are tailnet`() {
        listOf("100.64.0.0", "100.101.102.103", "100.127.255.255").forEach {
            assertEquals(it, "tailnet", redactedHost(it))
        }
    }

    @Test
    fun `addresses just outside the tailscale range are themselves`() {
        listOf("100.63.255.255", "100.128.0.1", "101.64.0.1", "10.64.0.1").forEach {
            assertEquals(it, redactedHost(it))
        }
    }

    @Test
    fun `any other host is itself, even one that only mentions ts net`() {
        assertEquals("archive.org", redactedHost("archive.org"))
        assertEquals("ts.net.example.org", redactedHost("ts.net.example.org"))
    }
}
