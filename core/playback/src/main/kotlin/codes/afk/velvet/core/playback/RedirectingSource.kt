package codes.afk.velvet.core.playback

import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.redactedHost
import java.io.IOException

/**
 * One open of a link: [ms] from asking until its response's headers came, and the [route] it took. [from] and [to] are
 * the hosts it was asked of and answered from, as a log may say them; [link] itself is for comparing in memory and
 * never leaves it.
 */
internal class LinkOpened(val link: Uri, val ms: Long, val route: LinkRoute, val from: String?, val to: String?)

/**
 * The network as the player, its read-ahead and the warm-up reach it: [upstream] (Media3's HTTP source, which follows
 * redirects) opened at where the link last led when [memory] knows it, else at the link. A link that redirects is
 * remembered; where it led is opened until it fails to (an HTTP error, a refused connection, a timeout: any failure to
 * open), and then it is forgotten and the link itself is opened, once, which redirects afresh.
 *
 * The request is otherwise the one asked for: the same position, length and headers. The add-on's headers are added
 * above this ([StreamHeaders], by the link's host), and Media3's source sent them to every hop of a redirect anyway, so
 * where the link led gets exactly what it got before.
 *
 * An open whose route for its link differs from the open before it (the first, a redirect followed again, where it led
 * reached, the fall back after that failed) is logged with the time to its response's headers and its route, by host
 * only ([redactedHost]); the read-ahead's pieces and the seeks that go the same way are not. Every open is reported to
 * [opened]. [getUri] is always the link asked for, never where it led: Media3's cache would otherwise record the
 * redirect's target, a debrid link with its token, in its index on the device.
 */
@OptIn(UnstableApi::class)
internal class RedirectingSource(
    private val upstream: DataSource,
    private val memory: RedirectMemory,
    private val logger: Logger,
    private val opened: (LinkOpened) -> Unit = {},
    private val nowMs: () -> Long = SystemClock::elapsedRealtime,
) : DataSource {
    private var link: Uri? = null

    override fun addTransferListener(transferListener: TransferListener) =
        upstream.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        val asked = dataSpec.uri
        link = asked
        val startedMs = nowMs()
        memory.targetOf(asked)?.let { target ->
            try {
                return upstream.open(dataSpec.withUri(target)).also {
                    report(asked, target, LinkRoute.Remembered, startedMs)
                }
            } catch (e: IOException) {
                memory.forget(asked)
                closeQuietly()
                // A load that was cancelled while it waited asks for nothing more.
                if (Thread.currentThread().isInterrupted) throw e
                logger.debug(
                    TAG,
                    "where ${hostOf(asked)} led failed (${e.javaClass.simpleName}); opening the link again",
                )
            }
        }
        val length = upstream.open(dataSpec)
        val landed = upstream.uri ?: asked
        val redirected = landed != asked
        if (redirected) memory.remember(asked, landed)
        report(asked, landed, if (redirected) LinkRoute.Redirected else LinkRoute.Direct, startedMs)
        return length
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = upstream.read(buffer, offset, length)

    override fun getUri(): Uri? = link

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        link = null
        upstream.close()
    }

    private fun closeQuietly() {
        try {
            upstream.close()
        } catch (_: IOException) {
            // Closing a source whose open failed has nothing left to fail on that matters.
        }
    }

    private fun report(asked: Uri, landed: Uri, route: LinkRoute, startedMs: Long) {
        val open = LinkOpened(asked, nowMs() - startedMs, route, hostOf(asked), hostOf(landed))
        if (memory.routeChanged(asked, route)) logger.debug(TAG, "open: ${open.ms} ms to headers, ${routeWords(open)}")
        opened(open)
    }

    /** Builds [RedirectingSource]s over [upstream]'s sources, sharing [memory]. */
    class Factory(
        private val upstream: DataSource.Factory,
        private val memory: RedirectMemory,
        private val logger: Logger,
        private val opened: (LinkOpened) -> Unit = {},
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            RedirectingSource(upstream.createDataSource(), memory, logger, opened)
    }

    private companion object {
        const val TAG = "Link"
    }
}

/** "redirected (a.example → cdn.example)", "where it last led (cdn.example)", "direct (cdn.example)". */
internal fun routeWords(open: LinkOpened): String =
    when (open.route) {
        LinkRoute.Direct -> "direct (${open.to})"
        LinkRoute.Redirected -> "redirected (${open.from} → ${open.to})"
        LinkRoute.Remembered -> "where it last led (${open.from} → ${open.to})"
    }

/** A link's host as a log line may say it: a Tailscale host as `tailnet`; never the link. */
internal fun hostOf(uri: Uri): String? = TrackMapping.hostOf(uri.toString())?.let(::redactedHost)
