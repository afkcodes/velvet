package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import codes.afk.velvet.core.model.PlaybackRequest

/**
 * The add-on's request headers, applied to every request the player makes to the stream's host: the first request, each
 * range request after a seek, and each retry. Other hosts (the servers external subtitles come from) never see them,
 * because the headers can carry debrid tokens.
 */
@OptIn(UnstableApi::class)
internal class StreamHeaders {
    private class Scope(val host: String, val headers: Map<String, String>)

    // Written on the main thread by prepare, read on the loading thread by every request.
    @Volatile private var scope: Scope? = null

    fun use(request: PlaybackRequest) {
        scope =
            request.url
                .toUri()
                .host
                ?.takeIf { request.requestHeaders.isNotEmpty() }
                ?.let {
                    Scope(it.lowercase(), request.requestHeaders.toMap())
                }
    }

    /** A factory whose data sources add the headers, then read through [upstream]. */
    fun wrap(upstream: DataSource.Factory): DataSource.Factory =
        ResolvingDataSource.Factory(upstream) { dataSpec -> withHeaders(dataSpec) }

    private fun withHeaders(dataSpec: DataSpec): DataSpec {
        val current = scope ?: return dataSpec
        return if (dataSpec.uri.host.equals(current.host, ignoreCase = true)) {
            dataSpec.withAdditionalHeaders(current.headers)
        } else {
            dataSpec
        }
    }
}
