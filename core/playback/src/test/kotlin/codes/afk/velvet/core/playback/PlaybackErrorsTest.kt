package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class PlaybackErrorsTest {
    private fun exception(code: Int, cause: Throwable? = null) = PlaybackException("test", cause, code)

    private fun httpStatus(status: Int) =
        exception(
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            HttpDataSource.InvalidResponseCodeException(
                status,
                null,
                IOException(),
                emptyMap(),
                DataSpec(Uri.parse("https://cdn.example/a.mkv")),
                ByteArray(0),
            ),
        )

    @Test
    fun `dropped connections and timeouts are network errors the viewer can retry`() {
        listOf(
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                PlaybackException.ERROR_CODE_TIMEOUT,
            )
            .forEach { assertEquals(PlaybackError.Network, PlaybackErrors.map(exception(it))) }
        assertEquals(Recovery.RETRY, PlaybackError.Network.recovery)
    }

    @Test
    fun `an expired or revoked link is a source that is unavailable, with its status`() {
        assertEquals(PlaybackError.SourceUnavailable(403), PlaybackErrors.map(httpStatus(403)))
        assertEquals(PlaybackError.SourceUnavailable(404), PlaybackErrors.map(httpStatus(404)))
        assertEquals(PlaybackError.SourceUnavailable(410), PlaybackErrors.map(httpStatus(410)))
        assertEquals(PlaybackError.SourceUnavailable(401), PlaybackErrors.map(httpStatus(401)))
        assertEquals(Recovery.CHOOSE_ANOTHER_RELEASE, PlaybackError.SourceUnavailable(403).recovery)
    }

    @Test
    fun `a server failure or throttling is a network error, not a dead link`() {
        assertEquals(PlaybackError.Network, PlaybackErrors.map(httpStatus(500)))
        assertEquals(PlaybackError.Network, PlaybackErrors.map(httpStatus(503)))
        assertEquals(PlaybackError.Network, PlaybackErrors.map(httpStatus(429)))
        assertEquals(PlaybackError.Network, PlaybackErrors.map(httpStatus(408)))
    }

    @Test
    fun `a bad status without a response code in the cause is unavailable without a status`() {
        val error = PlaybackErrors.map(exception(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS))
        assertEquals(PlaybackError.SourceUnavailable(null), error)
    }

    @Test
    fun `missing files and refused access are unavailable sources`() {
        listOf(
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
                PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
            )
            .forEach { assertEquals(PlaybackError.SourceUnavailable(null), PlaybackErrors.map(exception(it))) }
    }

    @Test
    fun `malformed containers and manifests are corrupt media`() {
        listOf(
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            )
            .forEach { assertEquals(PlaybackError.CorruptMedia, PlaybackErrors.map(exception(it))) }
        assertEquals(Recovery.CHOOSE_ANOTHER_RELEASE, PlaybackError.CorruptMedia.recovery)
    }

    @Test
    fun `a container or manifest no extractor handles is unsupported, not damaged`() {
        listOf(
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
            )
            .forEach { assertEquals(PlaybackError.UnsupportedFormat, PlaybackErrors.map(exception(it))) }
    }

    @Test
    fun `formats the device cannot decode are unsupported`() {
        listOf(
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
            )
            .forEach { assertEquals(PlaybackError.UnsupportedFormat, PlaybackErrors.map(exception(it))) }
        assertEquals(Recovery.CHOOSE_ANOTHER_RELEASE, PlaybackError.UnsupportedFormat.recovery)
    }

    @Test
    fun `decoder and audio output failures can be retried`() {
        listOf(
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
                PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED,
            )
            .forEach { assertEquals(PlaybackError.DecoderFailure, PlaybackErrors.map(exception(it))) }
        assertEquals(Recovery.RETRY, PlaybackError.DecoderFailure.recovery)
    }

    @Test
    fun `anything else is unknown and can be retried`() {
        assertEquals(
            PlaybackError.Unknown,
            PlaybackErrors.map(exception(PlaybackException.ERROR_CODE_UNSPECIFIED)),
        )
        assertEquals(Recovery.RETRY, PlaybackError.Unknown.recovery)
    }

    @Test
    fun `the error never carries the link or the message`() {
        val error = PlaybackErrors.map(httpStatus(403))
        assertEquals("SourceUnavailable(httpCode=403)", error.toString())
    }
}
