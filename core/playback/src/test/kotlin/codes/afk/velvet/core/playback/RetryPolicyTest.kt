package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import java.io.FileNotFoundException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class RetryPolicyTest {
    private val policy = RetryPolicy()
    private val dataSpec = DataSpec(Uri.parse("https://cdn.example/a.mkv"))

    private fun info(error: IOException, errorCount: Int) =
        LoadErrorInfo(
            LoadEventInfo.Builder(1L, dataSpec, 0L).build(),
            MediaLoadData(C.DATA_TYPE_MEDIA),
            error,
            errorCount,
        )

    private fun status(code: Int) =
        HttpDataSource.InvalidResponseCodeException(code, null, null, emptyMap(), dataSpec, ByteArray(0))

    @Test
    fun `a dropped connection is retried with a growing delay up to 5 seconds`() {
        val drop = IOException("connection reset")
        assertEquals(0L, policy.getRetryDelayMsFor(info(drop, 1)))
        assertEquals(1_000L, policy.getRetryDelayMsFor(info(drop, 2)))
        assertEquals(3_000L, policy.getRetryDelayMsFor(info(drop, 4)))
        assertEquals(5_000L, policy.getRetryDelayMsFor(info(drop, 9)))
    }

    @Test
    fun `the viewer sees an error only after ten failed tries, about half a minute in`() {
        assertEquals(10, policy.getMinimumLoadableRetryCount(C.DATA_TYPE_MEDIA))
    }

    @Test
    fun `server errors and throttling are retried`() {
        listOf(408, 429, 500, 502, 503, 504).forEach {
            assertEquals("status $it", 1_000L, policy.getRetryDelayMsFor(info(status(it), 2)))
        }
    }

    @Test
    fun `a refused or missing link is not retried`() {
        listOf(400, 401, 403, 404, 410).forEach {
            assertEquals("status $it", C.TIME_UNSET, policy.getRetryDelayMsFor(info(status(it), 1)))
        }
    }

    @Test
    fun `a file that is not found is not retried`() {
        assertEquals(C.TIME_UNSET, policy.getRetryDelayMsFor(info(FileNotFoundException(), 1)))
    }
}
