package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import codes.afk.velvet.core.model.PlaybackRequest
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A link opened again goes straight to where it led, until that fails; the headers and the cache never change. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class RedirectingSourceTest {
    private val link = Uri.parse("https://resolver.example/resolve/torbox/secret-config/film.mkv")
    private val target = Uri.parse("https://cdn.debrid.example/dl/abc123/film.mkv?token=one")
    private val fresh = Uri.parse("https://cdn2.debrid.example/dl/def456/film.mkv?token=two")
    private var nowMs = 0L
    private val memory = RedirectMemory { nowMs }
    private val logger = RecordingLogger()
    private val resolver = Resolver(link, target)
    private val opens = mutableListOf<LinkOpened>()
    private val factory = RedirectingSource.Factory(resolver, memory, logger) { opens += it }

    private fun open(spec: DataSpec = DataSpec(link), through: DataSource.Factory = factory): DataSource =
        through.createDataSource().also { it.open(spec) }

    @Test
    fun `the second open of a link goes straight to where it led`() {
        open().close()
        open(DataSpec.Builder().setUri(link).setPosition(4_096).build()).close()

        assertEquals(listOf(link, target), resolver.asked.map { it.uri })
        assertEquals(4_096L, resolver.asked.last().position)
        assertEquals(listOf(LinkRoute.Redirected, LinkRoute.Remembered), opens.map { it.route })
    }

    @Test
    fun `a link that does not redirect is opened as it is every time`() {
        val plain = Uri.parse("https://plain.example/film.mkv")

        open(DataSpec(plain)).close()
        open(DataSpec(plain)).close()

        assertEquals(listOf(plain, plain), resolver.asked.map { it.uri })
        assertEquals(listOf(LinkRoute.Direct, LinkRoute.Direct), opens.map { it.route })
    }

    @Test
    fun `a refused target is forgotten and the link is opened again, once, which redirects afresh`() {
        open().close()
        resolver.refusing = target
        resolver.target = fresh

        open().close()
        open().close()

        assertEquals(listOf(link, target, link, fresh), resolver.asked.map { it.uri })
    }

    @Test
    fun `when the link itself is refused after its target failed, the open fails without asking again`() {
        open().close()
        resolver.refusing = target
        resolver.refusingLink = true

        assertThrows(InvalidResponseCodeException::class.java) { open() }
        assertEquals(listOf(link, target, link), resolver.asked.map { it.uri })
    }

    @Test
    fun `the add-on's headers reach where the link led exactly as they reached the link`() {
        val headers = StreamHeaders()
        headers.use(PlaybackRequest(link.toString(), "Film", requestHeaders = mapOf("Authorization" to "Bearer t")))
        val withHeaders = headers.wrap(factory)

        open(through = withHeaders).close()
        open(through = withHeaders).close()

        assertEquals(listOf(link, target), resolver.asked.map { it.uri })
        assertEquals(
            listOf(mapOf("Authorization" to "Bearer t"), mapOf("Authorization" to "Bearer t")),
            resolver.asked.map { it.httpRequestHeaders },
        )
    }

    @Test
    fun `the source says it reads the link, never where it led, so the cache never records a debrid link`() {
        val first = open()
        assertEquals(link, first.uri)
        first.close()

        val second = open()
        assertEquals(link, second.uri)
        second.close()
    }

    @Test
    fun `where a link led is kept for an hour at most`() {
        open().close()
        nowMs += RedirectMemory.KEEP_MS

        open().close()

        assertEquals(listOf(link, link), resolver.asked.map { it.uri })
    }

    @Test
    fun `a load cancelled while its remembered target failed asks for nothing more`() {
        open().close()
        resolver.refusing = target
        Thread.currentThread().interrupt()
        try {
            assertThrows(InvalidResponseCodeException::class.java) { open() }
        } finally {
            Thread.interrupted()
        }

        assertEquals(listOf(link, target), resolver.asked.map { it.uri })
        assertEquals(null, memory.targetOf(link))
    }

    @Test
    fun `an open is logged with its time and route by host alone when its route changes, not every piece`() {
        // The start redirects, then the index, the resume point and the read-ahead's pieces go where it led.
        repeat(4) { open().close() }
        // Where it led fails: the link is opened again, which redirects afresh, and the next piece goes there.
        resolver.refusing = target
        resolver.target = fresh
        repeat(2) { open().close() }

        val lines = logger.lines.filter { it.startsWith("Link: open:") }
        assertEquals(4, lines.size)
        assertTrue(lines[0], lines[0].contains("redirected (resolver.example → cdn.debrid.example)"))
        assertTrue(lines[1], lines[1].contains("where it last led (resolver.example → cdn.debrid.example)"))
        assertTrue(lines[2], lines[2].contains("redirected (resolver.example → cdn2.debrid.example)"))
        assertTrue(lines[3], lines[3].contains("where it last led (resolver.example → cdn2.debrid.example)"))
        assertEquals(6, opens.size)
        logger.lines.forEach { line ->
            listOf("secret-config", "abc123", "def456", "token", "/resolve/").forEach {
                assertFalse(line, line.contains(it))
            }
        }
    }
}

/**
 * A pretend HTTP source as Media3's follows redirects: [link] lands on [target], anything else answers itself; a link
 * it is [refusing] (or the link itself, with [refusingLink]) is refused with a 403. Every open is recorded as asked.
 */
@OptIn(UnstableApi::class)
private class Resolver(private val link: Uri, var target: Uri) : DataSource.Factory {
    val asked = mutableListOf<DataSpec>()
    var refusing: Uri? = null
    var refusingLink = false

    override fun createDataSource(): DataSource =
        object : BaseDataSource(/* isNetwork= */ true) {
            private var landed: Uri? = null

            override fun open(dataSpec: DataSpec): Long {
                asked += dataSpec
                val refused = dataSpec.uri == refusing || (refusingLink && dataSpec.uri == link)
                if (refused)
                    throw InvalidResponseCodeException(403, null, IOException(), emptyMap(), dataSpec, ByteArray(0))
                landed = if (dataSpec.uri == link) target else dataSpec.uri
                return BYTES
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = C.RESULT_END_OF_INPUT

            override fun getUri(): Uri? = landed

            override fun close() {
                landed = null
            }
        }

    private companion object {
        const val BYTES = 8L
    }
}
