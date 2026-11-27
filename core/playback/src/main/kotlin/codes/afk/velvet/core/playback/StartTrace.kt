package codes.afk.velvet.core.playback

import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.model.StartLead
import java.util.Locale

/**
 * Follows the start of the media prepared, step by step: prepare ([begin]), the first open of its link ([opened], on a
 * loading thread), the first byte of its media ([read], on the player's loading thread), its tracks and its first frame
 * (the player's events, on the main thread). At the first frame it puts them together, with what the start took before
 * prepare ([PlaybackRequest.lead]), into one [StartTimeline], logs it in one line (hosts only, never a link) and keeps
 * it for the stats. Side-loaded subtitle files are not the media: their opens and bytes don't count.
 *
 * Times are the player's clock, `SystemClock.elapsedRealtime` ([nowMs] for the loading threads' steps).
 */
@OptIn(UnstableApi::class)
internal class StartTrace(
    private val logger: Logger? = null,
    private val nowMs: () -> Long = SystemClock::elapsedRealtime,
) : AnalyticsListener {
    private class Began(val lead: StartLead?, val atMs: Long, val host: String?, val subtitles: Set<String>)

    /** The first byte of the media came at [atMs], after [open] (null: no open of the link came before it). */
    private class Answered(val atMs: Long, val open: LinkOpened?) {
        val answer: LinkAnswer
            get() = open?.let { LinkAnswer.FromLink(it.ms, it.route) } ?: LinkAnswer.FromStorage
    }

    @Volatile private var began: Began? = null
    @Volatile private var linkOpen: LinkOpened? = null
    @Volatile private var answered: Answered? = null
    private var tracksAtMs: Long? = null

    /** The start put together at its first frame; null until then. */
    var timeline: StartTimeline? = null
        private set

    /** Whether the first byte of the media has come since it was prepared. */
    val hasAnswer: Boolean
        get() = answered != null

    /** [request] was prepared at [atMs]: a new start (none: nothing is followed). */
    fun begin(request: PlaybackRequest?, atMs: Long?) {
        began =
            if (request == null || atMs == null) null
            else Began(request.lead, atMs, hostOf(request.url.toUri()), request.subtitles.map { it.url }.toSet())
        linkOpen = null
        answered = null
        tracksAtMs = null
        timeline = null
    }

    /** An open of a link was answered: the first of the media's before its first byte is how the start was answered. */
    fun opened(open: LinkOpened) {
        val start = began ?: return
        if (linkOpen == null && answered == null && open.link.toString() !in start.subtitles) linkOpen = open
    }

    /** The player read bytes from [uri]: the first of the media's is when the link answered. */
    fun read(uri: Uri?) {
        val start = began ?: return
        val media = uri?.toString()?.let { it !in start.subtitles } == true
        if (answered == null && media) answered = Answered(nowMs(), linkOpen)
    }

    override fun onTracksChanged(eventTime: EventTime, tracks: Tracks) {
        if (began != null && tracksAtMs == null && !tracks.isEmpty) tracksAtMs = eventTime.realtimeMs
    }

    override fun onRenderedFirstFrame(eventTime: EventTime, output: Any, renderTimeMs: Long) {
        val start = began ?: return
        if (timeline != null) return
        val reply = answered
        val built =
            startTimelineOf(start.lead, start.atMs, reply?.atMs, reply?.answer, tracksAtMs, eventTime.realtimeMs)
        timeline = built
        logger?.debug(TAG, startLine(built, start.host, reply?.open))
    }

    private companion object {
        const val TAG = "Start"
    }
}

/**
 * The steps of a start that took [lead] before it was prepared at [preparedAtMs], whose first byte came at
 * [answeredAtMs] ([answer] says how), whose tracks were known at [tracksAtMs] and whose first frame was shown at
 * [frameAtMs]: each step the time since the one before it that was seen, never less than nothing.
 */
internal fun startTimelineOf(
    lead: StartLead?,
    preparedAtMs: Long,
    answeredAtMs: Long?,
    answer: LinkAnswer?,
    tracksAtMs: Long?,
    frameAtMs: Long,
): StartTimeline {
    val answeredMs = answeredAtMs?.let { (it - preparedAtMs).coerceAtLeast(0) }
    val tracksMs = tracksAtMs?.let { (it - (answeredAtMs ?: preparedAtMs)).coerceAtLeast(0) }
    val frameMs = (frameAtMs - (tracksAtMs ?: answeredAtMs ?: preparedAtMs)).coerceAtLeast(0)
    val total = (lead?.totalMs ?: 0) + (frameAtMs - preparedAtMs).coerceAtLeast(0)
    return StartTimeline(total, lead, answeredMs, answer, tracksMs, frameMs)
}

/**
 * The start in one log line: "start: 1.4 s · release chosen 0.1 s · player opened 0.3 s · prepare called 0.0 s · link
 * answered 0.6 s (redirected (a.example → cdn.example), headers in 0.5 s) · tracks known 0.2 s · first frame 0.2 s".
 * Hosts only ([host] is the link's, [open] how it was reached), never a link.
 */
internal fun startLine(timeline: StartTimeline, host: String?, open: LinkOpened?): String {
    val lead = timeline.lead
    val answer = timeline.answer?.let { answerWords(it, host, open) }
    return listOfNotNull(
            "start: ${seconds(timeline.totalMs)}",
            lead?.choosingMs?.let { "release chosen ${seconds(it)}" },
            lead?.openingMs?.let { "player opened ${seconds(it)}" },
            lead?.let { "prepare called ${seconds(it.preparingMs)}" },
            timeline.answeredMs?.let { ms -> "link answered ${seconds(ms)}" + answer?.let { " ($it)" }.orEmpty() },
            timeline.tracksMs?.let { "tracks known ${seconds(it)}" },
            "first frame ${seconds(timeline.frameMs)}",
        )
        .joinToString(" · ")
}

/** "from storage", or the route the link took ([open]'s, by host) and the time to its headers. */
private fun answerWords(answer: LinkAnswer, host: String?, open: LinkOpened?): String =
    when (answer) {
        LinkAnswer.FromStorage -> "from storage"
        is LinkAnswer.FromLink ->
            (open?.let(::routeWords) ?: "${answer.route.name.lowercase(Locale.ROOT)} ($host)") +
                ", headers in ${seconds(answer.headersMs)}"
    }

private const val MS_PER_SECOND = 1_000.0

private fun seconds(ms: Long): String = String.format(Locale.ROOT, "%.1f s", ms / MS_PER_SECOND)
