package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.DomainError
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ErrorMappingTest {
    @Test
    fun `socket timeouts and call timeouts are timeouts`() {
        assertEquals(DomainError.Timeout, SocketTimeoutException("Read timed out").toDomainError())
        assertEquals(DomainError.Timeout, InterruptedIOException("timeout").toDomainError())
    }

    @Test
    fun `other transport failures are network errors`() {
        assertEquals(DomainError.Network, IOException("boom").toDomainError())
        assertEquals(DomainError.Network, UnknownHostException("aio.example.net").toDomainError())
        assertEquals(DomainError.Network, ConnectException("refused").toDomainError())
        assertEquals(DomainError.Network, SSLHandshakeException("bad cert").toDomainError())
    }

    @Test
    fun `success statuses are not errors`() {
        listOf(200, 204, 299).forEach { assertNull("status $it", httpFailure(it)) }
    }

    @Test
    fun `401 and 403 mean the credentials were refused`() {
        assertEquals(DomainError.Unauthorized, httpFailure(401))
        assertEquals(DomainError.Unauthorized, httpFailure(403))
    }

    @Test
    fun `404 means not found`() {
        assertEquals(DomainError.NotFound, httpFailure(404))
    }

    @Test
    fun `any other error status keeps its code`() {
        assertEquals(DomainError.Http(429), httpFailure(429))
        assertEquals(DomainError.Http(500), httpFailure(500))
        assertEquals(DomainError.Http(503), httpFailure(503))
    }

    @Test
    fun `redirect statuses that reach us are errors too`() {
        assertEquals(DomainError.Http(304), httpFailure(304))
    }
}
