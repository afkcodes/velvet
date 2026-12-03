package codes.afk.velvet.core.addons

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

// Debrid add-ons sometimes answer a link with a short clip ("not available", "downloading", "limit reached") instead of
// the video. What gives such a placeholder away: before it is opened, a stated size no video of that length can have;
// once it is open, a file far too short, or far too small, to be the release.

/**
 * Below this, in bits per second over the whole runtime, a file can't be the video: it is what the sound alone takes in
 * the smallest encodes (64 kb/s AAC), so nothing is left for a picture. 58 MB for two hours, 22 MB for 45 minutes.
 */
private const val LEAST_VIDEO_BPS = 64_000L

/** A file that plays longer than this is never a placeholder: the clips add-ons answer with are under two minutes. */
private val LONGEST_CLIP = 3.minutes

/** With no runtime to hold a film's file against, only its sizes tell, so the clip must be this short as well. */
private val LONGEST_CLIP_OF_UNKNOWN_FILM = 1.minutes

/** A file this large is never a placeholder: 3 minutes at 13 Mb/s. Its length is misread, as of a broken TS file. */
private const val LARGEST_CLIP_BYTES = 300_000_000L

/** A clip plays at most a tenth of the runtime: cuts of a film, and films in two or three files, stay far above it. */
private const val RUNTIME_PARTS = 10

/**
 * From this share of the stated size, the file is the release itself: add-ons round sizes and mix GB with GiB (7 %
 * apart), and some state the folder's.
 */
private const val SAME_SIZE_SHARE = 0.75

/** Up to this share of the stated size, the file is another one than stated: a clip, or one file out of a pack. */
private const val OTHER_FILE_SHARE = 0.1

/** A file the player has opened: how long it plays, and its size as its server says it (null: not said). */
public data class OpenedFile(val duration: Duration, val sizeBytes: Long?)

/** How long a video is said to be, and how far that can be trusted. */
public sealed interface SaidLength {
    /** A film: its own [runtime], null when its meta doesn't say. */
    public data class Film(val runtime: Duration?) : SaidLength

    /** A regular episode: only its series' [typical] episode is known, null when its meta doesn't say. */
    public data class Episode(val typical: Duration?) : SaidLength

    /** Nothing that says how long this one is: a special, an extra, or a type that is neither. */
    public data object Unsaid : SaidLength
}

/**
 * Whether a release stated to be [sizeBytes] is too small to be a video of [runtime] ([LEAST_VIDEO_BPS]). False when
 * either is unknown. A size too large is never held against it: it may be a whole season's.
 */
internal fun isTooSmallFor(runtime: Duration?, sizeBytes: Long?): Boolean =
    bitrateOf(sizeBytes, runtime)?.let { it < LEAST_VIDEO_BPS } == true

/**
 * Whether the file [opened] for a release stated to be [statedBytes] (null: not said), of a video that is [said] long,
 * is a placeholder clip and not the video. Told only by strong signs, so that a real video is never taken for one: when
 * they are not enough, it is not a placeholder.
 * - Never when it plays longer than [LONGEST_CLIP], holds [LARGEST_CLIP_BYTES] or more, or its size is near the stated
 *   one ([SAME_SIZE_SHARE]): that is the real file, whatever its length.
 * - A film's runtime is its own, so a clip of at most a tenth of it is enough. With no runtime, a clip of a minute at
 *   most whose size is a tenth of the stated one at most.
 * - An episode's runtime is only typical, and its stated size may be the whole season's, so neither is enough alone: a
 *   tenth of the runtime at most and a tenth of the stated size at most.
 * - A special, or anything else whose length nobody says, is never judged.
 */
public fun isPlaceholder(opened: OpenedFile, statedBytes: Long?, said: SaidLength): Boolean {
    val share = opened.shareOf(statedBytes)
    val isOtherFile = share != null && share <= OTHER_FILE_SHARE
    return opened.couldBeClip(share) && opened.isTooShortFor(said, isOtherFile)
}

/** The file's size as a share of the stated one; null when either is unknown. */
private fun OpenedFile.shareOf(statedBytes: Long?): Double? {
    val stated = statedBytes?.takeIf { it > 0 } ?: return null
    return sizeBytes?.let { it.toDouble() / stated }
}

private fun OpenedFile.couldBeClip(share: Double?): Boolean =
    duration <= LONGEST_CLIP &&
        (sizeBytes == null || sizeBytes < LARGEST_CLIP_BYTES) &&
        (share == null || share < SAME_SIZE_SHARE)

private fun OpenedFile.isTooShortFor(said: SaidLength, isOtherFile: Boolean): Boolean =
    when (said) {
        is SaidLength.Film ->
            if (said.runtime == null) isOtherFile && duration <= LONGEST_CLIP_OF_UNKNOWN_FILM
            else isShortOf(said.runtime)
        is SaidLength.Episode -> isOtherFile && said.typical != null && isShortOf(said.typical)
        SaidLength.Unsaid -> false
    }

private fun OpenedFile.isShortOf(runtime: Duration): Boolean = duration <= runtime / RUNTIME_PARTS
