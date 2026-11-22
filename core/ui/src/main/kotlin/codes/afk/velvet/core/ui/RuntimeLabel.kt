package codes.afk.velvet.core.ui

private const val MINUTES_PER_HOUR = 60

private val MinutesOnly = Regex("""^\s*(\d+)\s*min(?:ute)?s?\s*$""", RegexOption.IGNORE_CASE)

/** "45 min" under an hour, "2 h 3 min" from an hour up, "3 h" on the hour, as the Home mock writes them. */
internal fun minutesLabel(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return when {
        hours == 0 -> "$minutes min"
        rest == 0 -> "$hours h"
        else -> "$hours h $rest min"
    }
}

/**
 * An add-on's runtime ("173 min") as the design writes it ("2 h 53 min"). Add-ons write runtimes in many ways; one that
 * is not a plain number of minutes is left exactly as it came.
 */
public fun formatRuntime(raw: String): String =
    MinutesOnly.matchEntire(raw)?.groupValues?.get(1)?.toIntOrNull()?.let(::minutesLabel) ?: raw
