package codes.afk.velvet.core.ui

private const val MINUTES_PER_HOUR = 60

private val MinutesOnly = Regex("""^\s*(\d+)\s*min(?:ute)?s?\s*$""", RegexOption.IGNORE_CASE)

/** "45 min" under an hour, "2 h 53 min" from an hour up (minutes always two digits there). */
internal fun minutesLabel(minutes: Int): String =
    if (minutes < MINUTES_PER_HOUR) {
        "$minutes min"
    } else {
        "${minutes / MINUTES_PER_HOUR} h ${(minutes % MINUTES_PER_HOUR).toString().padStart(2, '0')} min"
    }

/**
 * An add-on's runtime ("173 min") as the design writes it ("2 h 53 min"). Add-ons write runtimes in many ways; one that
 * is not a plain number of minutes is left exactly as it came.
 */
public fun formatRuntime(raw: String): String =
    MinutesOnly.matchEntire(raw)?.groupValues?.get(1)?.toIntOrNull()?.let(::minutesLabel) ?: raw
