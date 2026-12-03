package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.model.PlayedRelease
import codes.afk.velvet.core.model.key

/**
 * The release among these that is the [failed] one again, freshly offered by the add-ons, or null when none is (see the
 * other [sameReleaseAs], which says how a release is told).
 */
public fun List<Release>.sameReleaseAs(failed: ChosenStream): Release? = sameReleaseAs(playedReleaseOf(failed))

/**
 * The release among these that is the [played] one again, or null when none is. Add-ons hand out a new link for the
 * same file each time they are asked, so a release is told by what it is, never by its link. Two releases are the same
 * when:
 * 1. they share a `bingeGroup` and a file name, or
 * 2. they share a release name and a size.
 *
 * Ones from the add-on that offered the [played] release come first (the first of them in the given order, which is the
 * ranking's), then the same release from any other add-on. When its add-on is not known, all count alike. A Torrent
 * stream has no playable link, so no info hash ever reaches this comparison.
 */
public fun List<Release>.sameReleaseAs(played: PlayedRelease): Release? {
    val same = filter { it.isSameFileAs(played) }
    return same.firstOrNull { it.addon.key.value == played.addon } ?: same.firstOrNull()
}

/** What names [release] apart from its link, as Resume remembers it (see [PlayedRelease]). */
public fun playedReleaseOf(release: Release): PlayedRelease =
    PlayedRelease(
        addon = release.addon.key.value,
        bingeGroup = release.stream.hints.bingeGroup,
        fileName = release.stream.hints.filename,
        name = release.name,
        sizeBytes = release.sizeBytes ?: release.stream.hints.videoSize,
    )

// A choice is told by the hints of the stream it plays; without its release, its add-on and name are unknown.
internal fun playedReleaseOf(choice: ChosenStream): PlayedRelease =
    PlayedRelease(
        addon = choice.release?.addon?.key?.value.orEmpty(),
        bingeGroup = choice.stream.hints.bingeGroup,
        fileName = choice.stream.hints.filename,
        name = choice.release?.name,
        sizeBytes = choice.release?.sizeBytes ?: choice.stream.hints.videoSize,
    )

internal fun Release.isSameFileAs(played: PlayedRelease): Boolean {
    val hints = stream.hints
    val group = played.bingeGroup
    val file = played.fileName
    val sameGroupAndFile = group != null && file != null && hints.bingeGroup == group && hints.filename == file
    val sameNameAndSize =
        played.name != null && played.sizeBytes != null && name == played.name && sizeBytes == played.sizeBytes
    return sameGroupAndFile || sameNameAndSize
}
