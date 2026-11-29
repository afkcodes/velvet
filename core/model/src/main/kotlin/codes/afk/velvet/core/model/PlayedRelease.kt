package codes.afk.velvet.core.model

/**
 * The release a video last played on, kept so Resume plays it again rather than Play's pick of the day: what names it
 * apart from its link, the way the player finds a release again after a failure. Never a link, nothing secret; but a
 * file's name says what the viewer watches, so [toString] leaves the names out, and they are never logged.
 *
 * @property addon the add-on that offered it, by its key (the hash of its link, never the link itself).
 * @property bingeGroup the add-on's group for it (`behaviorHints.bingeGroup`), when it gave one.
 * @property fileName its file's name, as the add-on's hints give it.
 * @property name its name as Velvet reads it (from its file's name, else the stream's words).
 * @property sizeBytes its file's size.
 */
public data class PlayedRelease(
    val addon: String,
    val bingeGroup: String?,
    val fileName: String?,
    val name: String?,
    val sizeBytes: Long?,
) {
    override fun toString(): String =
        "PlayedRelease(addon=$addon, grouped=${bingeGroup != null}, named=${fileName != null || name != null}, " +
            "sizeBytes=$sizeBytes)"
}
