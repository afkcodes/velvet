package codes.afk.velvet.core.model

/**
 * What names a release apart from its link. Debrid links expire and rotate, so the storage buffer keeps a release's
 * bytes under its identity (the player's `StorageKeys`), and a fresh link to the same release (expired-link recovery)
 * reads what the old one downloaded.
 *
 * Not a secret, but a file name says what the viewer watches: [toString] leaves it out, and it is never logged above
 * debug.
 *
 * @property addon the add-on that offered it, by its key (the hash of its link, never the link itself).
 * @property fileName its file's name.
 * @property sizeBytes its file's size.
 * @property infoHash its torrent's info hash, when the add-on gave one.
 */
public data class ReleaseIdentity(
    val addon: String,
    val fileName: String?,
    val sizeBytes: Long?,
    val infoHash: String? = null,
) {
    override fun toString(): String =
        "ReleaseIdentity(addon=$addon, named=${fileName != null}, sizeBytes=$sizeBytes, infoHash=${infoHash != null})"
}
