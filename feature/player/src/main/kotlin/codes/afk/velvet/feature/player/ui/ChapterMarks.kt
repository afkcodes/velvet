package codes.afk.velvet.feature.player.ui

import android.content.res.Resources
import codes.afk.velvet.feature.player.ChapterUi
import codes.afk.velvet.feature.player.R
import kotlinx.collections.immutable.ImmutableList

/** The title of the chapter [positionMs] is in, when the file names it; null before the first and for one unnamed. */
internal fun chapterTitleAt(chapters: ImmutableList<ChapterUi>, positionMs: Long): String? =
    chapters.lastOrNull { it.startMs <= positionMs }?.title

/** Where in [chapters] the chapter [positionMs] is in stands; -1 before the first. */
internal fun chapterIndexAt(chapters: ImmutableList<ChapterUi>, positionMs: Long): Int = chapters.indexOfLast {
    it.startMs <= positionMs
}

/** A chapter's name in a list: its own, else its place, "Chapter 3" for the one at [index] 2. */
internal fun ChapterUi.name(index: Int, resources: Resources): String =
    title ?: resources.getString(R.string.player_chapter_number, index + 1)
