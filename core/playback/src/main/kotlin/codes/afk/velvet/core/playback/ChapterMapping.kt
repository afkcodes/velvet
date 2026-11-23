package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.Chapter as ContainerChapter

/**
 * The chapters the container lists, which Media3's extractors attach to a track's metadata (Matroska does; most
 * containers list none). Hidden chapters and chapters without a name are left out; the rest come in time order.
 */
@OptIn(UnstableApi::class)
internal fun chaptersOf(tracks: Tracks): List<Chapter> =
    tracks.groups
        .flatMap { group -> (0 until group.length).map { group.getTrackFormat(it).metadata } }
        .flatMap { metadata -> (0 until (metadata?.length() ?: 0)).mapNotNull { metadata?.get(it) } }
        .filterIsInstance<ContainerChapter>()
        .filterNot { it.isHidden }
        .mapNotNull { chapter ->
            chapter.title?.value?.takeIf { it.isNotBlank() }?.let { Chapter(it, chapter.startTimeMs) }
        }
        .distinct()
        .sortedBy { it.startMs }
