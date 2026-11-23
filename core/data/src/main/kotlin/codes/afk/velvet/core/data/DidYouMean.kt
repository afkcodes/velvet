package codes.afk.velvet.core.data

import java.util.Locale

/** How many alternatives "Did you mean" offers. */
public const val MAX_SUGGESTIONS: Int = 3

/** Shorter prefixes match too much to be a good guess. */
private const val MIN_PREFIX = 3

/** Shorter queries are too short to tell a typo from another word. */
private const val MIN_TYPO_LENGTH = 4

/** A typo is one slip per this many letters, at most two. */
private const val LETTERS_PER_SLIP = 5
private const val MAX_SLIPS = 2

/**
 * Alternatives to offer when a search found nothing, best first, at most [MAX_SUGGESTIONS], none equal to [query]. Pure
 * and local: it knows only [known], the names the viewer has met (recent searches first, then titles), and the query.
 *
 * 1. The closest known name within a typo or two (a letter missing, extra, wrong or two swapped), so "dune prophcy"
 *    finds "Dune: Prophecy". The nearest wins; of equals the one listed first.
 * 2. The query without its last word, which is often the one that was wrong.
 * 3. The known name that starts with the longest start of the query ("dunx" finds "Dune").
 *
 * Suggestions are lower case, as a search is typed.
 */
public fun didYouMean(query: String, known: List<String>): List<String> {
    val wanted = query.trim().lowercase(Locale.ROOT)
    if (wanted.isEmpty()) return emptyList()
    val names = known.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct()
    return listOfNotNull(closestTo(wanted, names), withoutLastWord(wanted), longestKnownStart(wanted, names))
        .filter { it != wanted }
        .distinct()
        .take(MAX_SUGGESTIONS)
}

private fun closestTo(query: String, names: List<String>): String? {
    val letters = query.letters()
    if (letters.length < MIN_TYPO_LENGTH) return null
    val allowed = (letters.length / LETTERS_PER_SLIP).coerceIn(1, MAX_SLIPS)
    return names
        .map { it to editDistance(letters, it.letters()) }
        .filter { (name, distance) -> distance in 1..allowed && name != query }
        .minByOrNull { it.second }
        ?.first
}

private fun withoutLastWord(query: String): String? {
    val words = query.split(' ').filter { it.isNotEmpty() }
    return if (words.size > 1) words.dropLast(1).joinToString(" ") else null
}

private fun longestKnownStart(query: String, names: List<String>): String? {
    for (length in query.length - 1 downTo MIN_PREFIX) {
        val start = query.take(length).trimEnd()
        if (start.length < MIN_PREFIX) continue
        names
            .firstOrNull { it.startsWith(start) && it != query }
            ?.let {
                return it
            }
    }
    return null
}

private fun String.letters(): String = filter { it.isLetterOrDigit() }

/** The fewest single-letter changes (add, drop, replace, or swap two neighbours) that turn [a] into [b]. */
internal fun editDistance(a: String, b: String): Int {
    val rows = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in 0..a.length) rows[i][0] = i
    for (j in 0..b.length) rows[0][j] = j
    for (i in 1..a.length) {
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            var best = minOf(rows[i - 1][j] + 1, rows[i][j - 1] + 1, rows[i - 1][j - 1] + cost)
            if (isSwap(a, b, i, j)) best = minOf(best, rows[i - 2][j - 2] + 1)
            rows[i][j] = best
        }
    }
    return rows[a.length][b.length]
}

/** True when the letters at [i] and [j] (counting from one) are the two letters of a swap of neighbours. */
private fun isSwap(a: String, b: String, i: Int, j: Int): Boolean =
    i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]
