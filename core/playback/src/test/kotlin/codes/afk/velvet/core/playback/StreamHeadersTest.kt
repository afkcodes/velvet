package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.test.utils.FakeDataSet
import androidx.media3.test.utils.FakeDataSource
import codes.afk.velvet.core.model.PlaybackRequest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class StreamHeadersTest {
    private val headers = StreamHeaders()
    private val upstream = FakeDataSource(FakeDataSet().apply { newDefaultData().appendReadData(ByteArray(8)) })
    private val factory = headers.wrap { upstream as DataSource }

    private fun request(url: String, headers: Map<String, String>) =
        PlaybackRequest(url = url, title = "t", requestHeaders = headers)

    private fun open(spec: DataSpec): DataSpec {
        val source = factory.createDataSource()
        source.open(spec)
        source.close()
        return upstream.getAndClearOpenedDataSpecs().single()
    }

    private fun open(url: String): DataSpec = open(DataSpec(Uri.parse(url)))

    @Test
    fun `the add-on's headers go on every request to the stream's host`() {
        headers.use(request("https://cdn.example/movie.mkv", mapOf("Authorization" to "Bearer t", "Cookie" to "a=b")))
        assertEquals(
            mapOf("Authorization" to "Bearer t", "Cookie" to "a=b"),
            open("https://cdn.example/movie.mkv").httpRequestHeaders,
        )
        assertEquals(
            mapOf("Authorization" to "Bearer t", "Cookie" to "a=b"),
            open("https://cdn.example/other/part").httpRequestHeaders,
        )
    }

    @Test
    fun `headers are not sent to another host, such as a subtitle server`() {
        headers.use(request("https://cdn.example/movie.mkv", mapOf("Authorization" to "Bearer t")))
        assertEquals(emptyMap<String, String>(), open("https://subs.example/en.srt").httpRequestHeaders)
    }

    @Test
    fun `host names compare without regard to case`() {
        headers.use(request("https://CDN.Example/movie.mkv", mapOf("X-Key" to "1")))
        assertEquals(mapOf("X-Key" to "1"), open("https://cdn.example/movie.mkv").httpRequestHeaders)
    }

    @Test
    fun `a new request replaces the previous headers`() {
        headers.use(request("https://one.example/a.mkv", mapOf("X-Key" to "1")))
        headers.use(request("https://two.example/b.mkv", emptyMap()))
        assertEquals(emptyMap<String, String>(), open("https://one.example/a.mkv").httpRequestHeaders)
        assertEquals(emptyMap<String, String>(), open("https://two.example/b.mkv").httpRequestHeaders)
    }

    @Test
    fun `headers the data spec already has are kept`() {
        headers.use(request("https://cdn.example/a.mkv", mapOf("X-Key" to "1")))
        val spec =
            open(
                DataSpec.Builder()
                    .setUri("https://cdn.example/a.mkv")
                    .setHttpRequestHeaders(mapOf("Range-Hint" to "x"))
                    .build()
            )
        assertEquals(mapOf("X-Key" to "1", "Range-Hint" to "x"), spec.httpRequestHeaders)
    }
}
