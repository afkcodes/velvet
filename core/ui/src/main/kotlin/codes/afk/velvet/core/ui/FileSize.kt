package codes.afk.velvet.core.ui

import androidx.compose.runtime.Immutable
import java.util.Locale

private const val BYTES_PER_GB = 1_000_000_000L
private const val BYTES_PER_MB = 1_000_000L

/** A file size as a number and its unit, so a screen can set the unit smaller ("9.8 GB"). */
@Immutable public data class FileSize(val value: String, val unit: String)

/** "78.4 GB" from one gigabyte up, "372 MB" below; null when the size is unknown. */
public fun fileSizeOf(bytes: Long?): FileSize? =
    when {
        bytes == null || bytes <= 0 -> null
        bytes >= BYTES_PER_GB -> FileSize(String.format(Locale.ROOT, "%.1f", bytes.toDouble() / BYTES_PER_GB), "GB")
        else -> FileSize((bytes / BYTES_PER_MB).toString(), "MB")
    }
