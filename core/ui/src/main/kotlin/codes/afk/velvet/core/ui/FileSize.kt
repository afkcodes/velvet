package codes.afk.velvet.core.ui

import androidx.compose.runtime.Immutable
import java.util.Locale

private const val BYTES_PER_GB = 1_000_000_000L
private const val BYTES_PER_MB = 1_000_000L

/** A tenth of a gigabyte, and half of one: the step a size is written in and the point it rounds up from. */
private const val BYTES_PER_TENTH = 100_000_000L
private const val HALF_A_TENTH = 50_000_000L
private const val TENTHS = 10

/**
 * Below this a size in gigabytes has at most 14 significant digits (5 whole, 9 decimal), which a `Double` holds exactly
 * enough that "%.1f", rounding half up the digits it prints, rounds as the exact value does.
 */
internal const val EXACTLY_ROUNDED_BELOW = 100_000_000_000_000L

/** A file size as a number and its unit, so a screen can set the unit smaller ("9.8 GB"). */
@Immutable public data class FileSize(val value: String, val unit: String)

/** "78.4 GB" from one gigabyte up, "372 MB" below; null when the size is unknown. */
public fun fileSizeOf(bytes: Long?): FileSize? =
    when {
        bytes == null || bytes <= 0 -> null
        bytes >= BYTES_PER_GB -> FileSize(gigabytesOf(bytes), "GB")
        else -> FileSize((bytes / BYTES_PER_MB).toString(), "MB")
    }

/**
 * [bytes] in gigabytes to a tenth, rounded half up, as `String.format(Locale.ROOT, "%.1f", bytes / 1e9)` writes it, and
 * written by hand below [EXACTLY_ROUNDED_BELOW]: a list of sources writes hundreds, and formatting each was most of
 * what a row cost.
 */
internal fun gigabytesOf(bytes: Long): String {
    if (bytes >= EXACTLY_ROUNDED_BELOW) {
        return String.format(Locale.ROOT, "%.1f", bytes.toDouble() / BYTES_PER_GB)
    }
    val tenths = (bytes + HALF_A_TENTH) / BYTES_PER_TENTH
    return "${tenths / TENTHS}.${tenths % TENTHS}"
}
