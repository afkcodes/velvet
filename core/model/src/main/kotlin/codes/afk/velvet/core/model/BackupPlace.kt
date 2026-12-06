package codes.afk.velvet.core.model

import java.time.Instant

/** Where this device keeps the backups made and restored on it (ADR 0017). */
public sealed interface BackupPlace {
    /** The system's document picker: the viewer chooses the file each time. */
    public data object Picker : BackupPlace

    /**
     * No document picker (a TV): Velvet's own folder on shared storage, at [path] as `adb` and a file manager show it.
     * A backup is saved into it, and the ones copied into it are listed to restore.
     */
    public data class Folder(val path: String) : BackupPlace
}

/**
 * A backup in Velvet's folder: [document] opens it as a picked document does, [name] is the file's and [modified] when
 * it was last written. Never what is in it.
 */
public data class FolderBackup(val document: String, val name: String, val modified: Instant)
