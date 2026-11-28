package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.LinkAnswer
import codes.afk.velvet.core.playback.LinkRoute
import codes.afk.velvet.core.playback.NetworkDiagnostics
import codes.afk.velvet.core.playback.StartTimeline

/**
 * The stats' rows for the start: "Startup" with "Started in 1.4 s" and "Start" with its steps, once the first frame is
 * shown; without the engine's timeline, the time from prepare to the first frame alone.
 */
internal fun startRows(network: NetworkDiagnostics): List<StatRow> {
    val start =
        network.start
            ?: return listOfNotNull(network.startupMs?.let { StatRow("Startup", "${secondsLabel(it)} to first frame") })
    return listOf(StatRow("Startup", startedLabel(start)), StatRow("Start", startSteps(start)))
}

/** "Started in 1.4 s": from the viewer's tap (or the next episode's turn) to the first frame. */
private fun startedLabel(timeline: StartTimeline): String = "Started in ${secondsLabel(timeline.totalMs)}"

/**
 * The start's steps, each the time since the one before: "release chosen 0.1 s · player opened 0.3 s · prepare called
 * 0.0 s · link answered 0.6 s (redirected, headers in 0.5 s) · tracks known 0.2 s · first frame 0.2 s". A step that was
 * not part of the start (the next episode is neither chosen nor opened) is left out.
 */
private fun startSteps(timeline: StartTimeline): String {
    val lead = timeline.lead
    return listOfNotNull(
            lead?.choosingMs?.let { "release chosen ${secondsLabel(it)}" },
            lead?.openingMs?.let { "player opened ${secondsLabel(it)}" },
            lead?.let { "prepare called ${secondsLabel(it.preparingMs)}" },
            timeline.answeredMs?.let { ms ->
                "link answered ${secondsLabel(ms)}" + timeline.answer?.let { " (${answerWords(it)})" }.orEmpty()
            },
            timeline.tracksMs?.let { "tracks known ${secondsLabel(it)}" },
            "first frame ${secondsLabel(timeline.frameMs)}",
        )
        .joinToString(STAT_SEPARATOR)
}

/** "from storage", or how the link was reached and how long until its headers came: "redirected, headers in 0.5 s". */
private fun answerWords(answer: LinkAnswer): String =
    when (answer) {
        LinkAnswer.FromStorage -> "from storage"
        is LinkAnswer.FromLink -> "${routeWords(answer.route)}, headers in ${secondsLabel(answer.headersMs)}"
    }

private fun routeWords(route: LinkRoute): String =
    when (route) {
        LinkRoute.Direct -> "direct"
        LinkRoute.Redirected -> "redirected"
        LinkRoute.Remembered -> "where it last led"
    }
