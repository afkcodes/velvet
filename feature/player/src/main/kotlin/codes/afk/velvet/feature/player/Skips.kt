package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.IntroTimings
import codes.afk.velvet.core.model.SkipSpan
import codes.afk.velvet.core.playback.Chapter
import codes.afk.velvet.core.playback.PlayerController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update

/** What a skippable part of an episode is. */
internal enum class SkipKind {
    Intro,
    Recap,
}

/** A part of the video that can be skipped: from [startMs] to [endMs], where the next part starts. */
internal data class SkipWindow(val kind: SkipKind, val startMs: Long, val endMs: Long)

// Chapter titles, in English, any case, whole words: "Intro", "Opening", "Opening Credits", "OP"; "Recap",
// "Previously on…". A credits chapter at the end is up-next's (`creditsStartMs`), never a skip.
private val IntroName = Regex("""\b(intro|opening|op)\b""", RegexOption.IGNORE_CASE)
private val RecapName = Regex("""\b(recap|previously)\b""", RegexOption.IGNORE_CASE)

/** What [title] names, if it names a part to skip. */
internal fun skipKindOf(title: String): SkipKind? =
    when {
        IntroName.containsMatchIn(title) -> SkipKind.Intro
        RecapName.containsMatchIn(title) -> SkipKind.Recap
        else -> null
    }

/**
 * The parts of a video [durationMs] long that can be skipped, from its container's [chapters]: each chapter named as an
 * intro or a recap, until the chapter after it starts (the last one until the end, once the length is known). A chapter
 * without a name is never one.
 */
internal fun skipWindowsOf(chapters: List<Chapter>, durationMs: Long?): List<SkipWindow> =
    chapters.mapIndexedNotNull { index, chapter ->
        val kind = chapter.title?.let(::skipKindOf) ?: return@mapIndexedNotNull null
        val end = chapters.getOrNull(index + 1)?.startMs ?: durationMs
        end?.takeIf { it > chapter.startMs }?.let { SkipWindow(kind, chapter.startMs, it) }
    }

/**
 * The parts to skip in a video [durationMs] long (null until known): those named in its own [chapters], and, for a kind
 * the chapters do not name, what a timing database said ([online]). The file wins wherever it has an answer: another
 * release's cut may not match the database's. A part from the database is dropped when it is empty, ends before it
 * starts, or lies beyond the end of this video; one with no end runs to the end of the video.
 */
internal fun mergedSkipWindows(chapters: List<Chapter>, online: IntroTimings, durationMs: Long?): List<SkipWindow> {
    val fromFile = skipWindowsOf(chapters, durationMs)
    val named = fromFile.mapTo(mutableSetOf()) { it.kind }
    val fromOnline =
        listOfNotNull(
            online.intro?.let { windowOf(SkipKind.Intro, it, durationMs) },
            online.recap?.let { windowOf(SkipKind.Recap, it, durationMs) },
        )
    return (fromFile + fromOnline.filter { it.kind !in named }).sortedBy { it.startMs }
}

private fun windowOf(kind: SkipKind, span: SkipSpan, durationMs: Long?): SkipWindow? {
    val end = span.endMs ?: durationMs ?: return null
    val inside = durationMs == null || end <= durationMs
    return if (span.startMs >= 0 && end > span.startMs && inside) SkipWindow(kind, span.startMs, end) else null
}

/** The part to skip the playhead at [positionMs] is in, or null when it is in none (or already past it). */
internal fun skipAt(windows: List<SkipWindow>, positionMs: Long): SkipWindow? = windows.firstOrNull {
    positionMs >= it.startMs && positionMs < it.endMs
}

/** How often the playhead is looked at while the video has a part to skip: a pill late by half a second at most. */
internal const val SKIP_TICK_MILLIS = 500L

/**
 * Skip intro and skip recap. While the video has parts to skip ([mergedSkipWindows]: its chapters named so, and what a
 * timing database says of the episode), it follows the playhead and offers to skip the one it is in; never skipping by
 * itself, since the database's cut may not be this release's. A video with neither costs nothing. The pill itself shows
 * only while the controls are away (the screen decides).
 *
 * The database is asked beside playback, once for each video that plays: [playing] is the id of the video on the
 * controller, null before the first, and [timingsOf] answers none rather than fail or keep the viewer waiting.
 */
@OptIn(ExperimentalCoroutinesApi::class) // transformLatest: a new video drops the last one's answer
internal class SkipModel(
    private val controller: PlayerController,
    private val local: MutableStateFlow<Local>,
    private val playing: Flow<String?>,
    private val timingsOf: suspend (videoId: String) -> IntroTimings,
) {
    private val online: Flow<IntroTimings> =
        playing.distinctUntilChanged().transformLatest { videoId ->
            emit(IntroTimings.None)
            if (videoId != null) emit(timingsOf(videoId))
        }

    suspend fun run() {
        combine(controller.state.map { it.chapters to it.durationMs }.distinctUntilChanged(), online) { file, timings ->
                mergedSkipWindows(file.first, timings, file.second)
            }
            .distinctUntilChanged()
            .collectLatest { windows ->
                offer(null)
                while (windows.isNotEmpty()) {
                    offer(skipAt(windows, controller.currentPositionMs()))
                    delay(SKIP_TICK_MILLIS)
                }
            }
    }

    /** To the end of the part offered; the offer goes at once, not at the next look. */
    fun skip() {
        val offered = local.value.skip ?: return
        controller.seekTo(offered.targetMs)
        offer(null)
    }

    private fun offer(window: SkipWindow?) {
        val skip = window?.let { SkipUi(it.kind, it.endMs) }
        if (local.value.skip != skip) local.update { it.copy(skip = skip) }
    }
}
