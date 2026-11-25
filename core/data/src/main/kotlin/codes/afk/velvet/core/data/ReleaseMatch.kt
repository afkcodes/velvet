package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Release

/**
 * The release among these that is the [failed] one again, freshly offered by the add-ons, or null when none is. Add-ons
 * hand out a new link for the same file each time they are asked, so a release is told by what it is, never by its
 * link. Two releases are the same when:
 * 1. they share a `bingeGroup` and a file name, or
 * 2. they share a release name and a size.
 *
 * Ones from the add-on that offered the failed release come first (the first of them in the given order, which is the
 * ranking's), then the same release from any other add-on. When the failed release's add-on is not known, all count
 * alike. A Torrent stream has no playable link, so no info hash ever reaches this comparison.
 */
public fun List<Release>.sameReleaseAs(failed: ChosenStream): Release? {
    val same = filter { it.isSameFileAs(failed) }
    val addon = failed.release?.addon?.url
    return same.firstOrNull { it.addon.url == addon } ?: same.firstOrNull()
}

private fun Release.isSameFileAs(failed: ChosenStream): Boolean {
    val hints = stream.hints
    val before = failed.stream.hints
    val group = before.bingeGroup
    val file = before.filename
    val sameGroupAndFile = group != null && file != null && hints.bingeGroup == group && hints.filename == file
    val name = failed.release?.name
    val size = failed.release?.sizeBytes ?: before.videoSize
    val sameNameAndSize = name != null && size != null && this.name == name && sizeBytes == size
    return sameGroupAndFile || sameNameAndSize
}
