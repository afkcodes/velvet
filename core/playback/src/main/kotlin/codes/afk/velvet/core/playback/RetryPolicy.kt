package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo

/**
 * Reconnects after a network drop without losing the position: the loader retries the failed range in place, so the
 * player keeps its buffer and playback resumes where it stopped.
 *
 * Retries back off 0, 1, 2, 3, 4, then 5 seconds apart, and the viewer sees an error only after [MIN_RETRIES] failed
 * tries (about half a minute). A refused or missing link (4xx other than 408 and 429) is not retried: it won't come
 * back, and the viewer should pick another release at once.
 */
@OptIn(UnstableApi::class)
internal class RetryPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getMinimumLoadableRetryCount(dataType: Int): Int = MIN_RETRIES

    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorInfo): Long {
        val error = loadErrorInfo.exception
        if (error is InvalidResponseCodeException && !isTransient(error.responseCode)) return C.TIME_UNSET
        return super.getRetryDelayMsFor(loadErrorInfo)
    }

    companion object {
        private const val MIN_RETRIES = 10
        private const val REQUEST_TIMEOUT = 408
        private const val TOO_MANY_REQUESTS = 429
        private const val FIRST_SERVER_ERROR = 500

        /** Whether the same request may succeed later: server errors, throttling and timeouts. */
        fun isTransient(status: Int): Boolean =
            status >= FIRST_SERVER_ERROR || status == REQUEST_TIMEOUT || status == TOO_MANY_REQUESTS
    }
}
