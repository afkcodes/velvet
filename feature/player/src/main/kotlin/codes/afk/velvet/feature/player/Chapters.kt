package codes.afk.velvet.feature.player

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.playback.Chapter
import codes.afk.velvet.core.playback.PlayerController
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** How often the playhead is looked at to know which chapter it is in, while the video has chapters. */
internal const val CHAPTER_TICK_MILLIS = 500L

/** Within this much of a chapter's start, "previous chapter" goes to the one before it, as a CD player's back does. */
internal const val CHAPTER_RESTART_MS = 3_000L

/**
 * A chapter as the screens list it: where it starts, as a time too ("1:02:15"), and its [title] when the file names it;
 * a screen names an untitled one by its place ("Chapter 3").
 */
@Immutable internal data class ChapterUi(val startMs: Long, val time: String, val title: String?)

/**
 * The video's chapters for the screens: all of them in time order ([list], empty for a file without), and the index of
 * the one the playhead is in ([current]; null before the first).
 */
@Immutable
internal data class ChaptersUi(val list: ImmutableList<ChapterUi> = persistentListOf(), val current: Int? = null)

/** Where a chapter jump goes: to the chapter at an index of the list, or the next or the previous from the playhead. */
@Immutable
internal sealed interface ChapterJump {
    data class To(val index: Int) : ChapterJump

    data object Next : ChapterJump

    data object Previous : ChapterJump
}

internal fun chapterRowsOf(chapters: List<Chapter>): ImmutableList<ChapterUi> =
    chapters.map { ChapterUi(it.startMs, timeLabel(it.startMs), it.title) }.toImmutableList()

/** Where "next chapter" goes from [positionMs]: the start of the first chapter after it; null in the last one. */
internal fun nextChapterStart(chapters: List<Chapter>, positionMs: Long): Long? =
    chapters.firstOrNull { it.startMs > positionMs }?.startMs

/**
 * Where "previous chapter" goes from [positionMs]: back to the start of the chapter playing, or, within its first
 * [CHAPTER_RESTART_MS], to the start of the one before it (the film's start, before the first); null without chapters.
 */
internal fun previousChapterStart(chapters: List<Chapter>, positionMs: Long): Long? =
    if (chapters.isEmpty()) null
    else chapters.lastOrNull { it.startMs <= positionMs - CHAPTER_RESTART_MS }?.startMs ?: 0L

/** Where [jump] goes in [chapters] from [positionMs]: the start of a chapter, the film's start, or nowhere (null). */
internal fun chapterStartFor(jump: ChapterJump, chapters: List<Chapter>, positionMs: Long): Long? =
    when (jump) {
        is ChapterJump.To -> chapters.getOrNull(jump.index)?.startMs
        ChapterJump.Next -> nextChapterStart(chapters, positionMs)
        ChapterJump.Previous -> previousChapterStart(chapters, positionMs)
    }

/**
 * The chapters for the screens: the video's own ([chapterRowsOf]) as soon as the engine has them, and which one the
 * playhead is in, looked at twice a second only while there are chapters (a video with none costs nothing).
 */
internal class ChapterModel(private val controller: PlayerController, private val local: MutableStateFlow<Local>) {
    suspend fun run() {
        controller.state
            .map { it.chapters }
            .distinctUntilChanged()
            .collectLatest { chapters ->
                val rows = chapterRowsOf(chapters)
                local.update { it.copy(chapters = ChaptersUi(rows)) }
                while (chapters.isNotEmpty()) {
                    val position = controller.currentPositionMs()
                    val current = chapters.indexOfLast { it.startMs <= position }.takeIf { it >= 0 }
                    if (local.value.chapters.current != current) {
                        local.update { it.copy(chapters = ChaptersUi(rows, current)) }
                    }
                    delay(CHAPTER_TICK_MILLIS)
                }
            }
    }
}
