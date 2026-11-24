package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.Chapter
import codes.afk.velvet.core.playback.PlayerController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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
 * intro or a recap, until the chapter after it starts (the last one until the end, once the length is known).
 */
internal fun skipWindowsOf(chapters: List<Chapter>, durationMs: Long?): List<SkipWindow> =
    chapters.mapIndexedNotNull { index, chapter ->
        val kind = skipKindOf(chapter.title) ?: return@mapIndexedNotNull null
        val end = chapters.getOrNull(index + 1)?.startMs ?: durationMs
        end?.takeIf { it > chapter.startMs }?.let { SkipWindow(kind, chapter.startMs, it) }
    }

/** The part to skip the playhead at [positionMs] is in, or null when it is in none (or already past it). */
internal fun skipAt(windows: List<SkipWindow>, positionMs: Long): SkipWindow? = windows.firstOrNull {
    positionMs >= it.startMs && positionMs < it.endMs
}

/** How often the playhead is looked at while the video has a part to skip: a pill late by half a second at most. */
internal const val SKIP_TICK_MILLIS = 500L

/**
 * Skip intro and skip recap. While the video has chapters named so ([skipWindowsOf]), it follows the playhead and
 * offers to skip the one it is in; a video without them costs nothing. The pill itself shows only while the controls
 * are away (the screen decides).
 */
internal class SkipModel(private val controller: PlayerController, private val local: MutableStateFlow<Local>) {
    suspend fun run() {
        controller.state
            .map { skipWindowsOf(it.chapters, it.durationMs) }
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
