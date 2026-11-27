package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.Chapter as ContainerChapter

/**
 * The chapters the container lists, which the extractors put on its tracks' formats: Velvet's Matroska reader
 * ([MatroskaChapterExtractor]) and Media3's MP4 readers (Nero `chpl` and QuickTime chapter tracks). In time order, one
 * per start (a named one before one without a name), leaving out hidden chapters and those that start before the media
 * or at or past its end ([durationMs], when known). A chapter without a name keeps its place, untitled.
 */
@OptIn(UnstableApi::class)
internal fun chaptersOf(tracks: Tracks, durationMs: Long?): List<Chapter> =
    tracks.groups
        .asSequence()
        .flatMap { group -> (0 until group.length).asSequence().mapNotNull { group.getTrackFormat(it).metadata } }
        .flatMap { metadata -> (0 until metadata.length()).asSequence().map(metadata::get) }
        .filterIsInstance<ContainerChapter>()
        .filter { !it.isHidden && it.startTimeMs >= 0 && (durationMs == null || it.startTimeMs < durationMs) }
        .map { Chapter(it.startTimeMs, it.title?.value?.trim()?.takeIf(String::isNotEmpty)) }
        .sortedWith(compareBy({ it.startMs }, { it.title == null }))
        .distinctBy { it.startMs }
        .toList()
