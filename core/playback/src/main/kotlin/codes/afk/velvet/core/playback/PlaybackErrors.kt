package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException

/** Maps Media3's error codes to the typed errors the player screen explains. Messages and links are dropped. */
@OptIn(UnstableApi::class)
internal object PlaybackErrors {
    private val sourceUnavailable = PlaybackError.SourceUnavailable(httpCode = null)

    private val byErrorCode: Map<Int, PlaybackError> =
        mapOf(
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED to PlaybackError.Network,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT to PlaybackError.Network,
            PlaybackException.ERROR_CODE_TIMEOUT to PlaybackError.Network,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND to sourceUnavailable,
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION to sourceUnavailable,
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED to sourceUnavailable,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED to PlaybackError.CorruptMedia,
            // "Unsupported" means no extractor handles it (a streaming link of a kind the player has no module for,
            // an exotic container), not a damaged file.
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED to PlaybackError.UnsupportedFormat,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED to PlaybackError.CorruptMedia,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED to PlaybackError.UnsupportedFormat,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED to PlaybackError.UnsupportedFormat,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES to PlaybackError.UnsupportedFormat,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED to PlaybackError.DecoderFailure,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED to PlaybackError.DecoderFailure,
            PlaybackException.ERROR_CODE_DECODING_FAILED to PlaybackError.DecoderFailure,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED to PlaybackError.DecoderFailure,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED to PlaybackError.DecoderFailure,
        )

    fun map(exception: PlaybackException): PlaybackError =
        if (exception.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
            httpStatusError(exception)
        } else {
            byErrorCode[exception.errorCode] ?: PlaybackError.Unknown
        }

    // A 5xx or throttling answer comes from a server that may recover; any other status means this link is dead.
    private fun httpStatusError(exception: PlaybackException): PlaybackError {
        val status =
            generateSequence<Throwable>(exception) { it.cause }
                .filterIsInstance<InvalidResponseCodeException>()
                .firstOrNull()
                ?.responseCode
        return if (status != null && RetryPolicy.isTransient(status)) {
            PlaybackError.Network
        } else {
            PlaybackError.SourceUnavailable(status)
        }
    }
}
