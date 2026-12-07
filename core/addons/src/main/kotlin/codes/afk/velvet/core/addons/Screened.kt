package codes.afk.velvet.core.addons

/**
 * A regular expression behind a cheap test that every match of it passes ([mayMatch]): a text that fails the test is
 * not searched. Most of a stream's words name nothing a pattern looks for (a codec, a channel layout, a service, a
 * cut), and running every expression over all of them was most of what reading a stream cost. The test only ever says
 * no where the expression would too: it asks for characters every match must contain.
 *
 * A screen of letters is asked ignoring case one character at a time ([anyOf]), which passes every character that an
 * expression ignoring case matches one for one. So a screen never holds two letters one character can stand for when
 * case is folded (`ss` as ß, and the ligatures of `ff`, `fi`, `fl` and `st`), and the tests hold every screen to its
 * expression ([all]).
 *
 * An expression whose start is costly to try (many alternatives, each behind a lookbehind) may be searched as
 * [searched]: the same expression after a lookahead for the characters a match can begin with, so most places fail on
 * one test.
 */
internal class Screened(
    val regex: Regex,
    private val mayMatch: (String) -> Boolean,
    private val searched: Regex = regex,
) {
    init {
        synchronized(made) { made += this }
    }

    fun containsMatchIn(text: String): Boolean = mayMatch(text) && searched.containsMatchIn(text)

    fun find(text: String): MatchResult? = if (mayMatch(text)) searched.find(text) else null

    /**
     * Every match in [text], in order, found with one matcher: Kotlin's `findAll` makes a new one for each match, and
     * on Android each new matcher copies the whole text into ICU, so a long text with many matches cost its length
     * again for every one of them.
     */
    fun findAll(text: String): List<Match> {
        if (!mayMatch(text)) return emptyList()
        val matcher = searched.toPattern().matcher(text)
        val found = ArrayList<Match>()
        while (matcher.find()) {
            found +=
                Match(
                    matcher.start(),
                    matcher.group(),
                    if (matcher.groupCount() > 0) matcher.group(1).orEmpty() else "",
                )
        }
        return found
    }

    fun replace(text: String, replacement: String): String =
        if (mayMatch(text)) searched.replace(text, replacement) else text

    companion object {
        private val made = mutableListOf<Screened>()

        /** Every screened expression made so far: the tests hold each screen to its expression. */
        val all: List<Screened>
            get() = synchronized(made) { made.toList() }
    }
}

/**
 * One match of a [Screened] expression: where it [start]s, its [value], and its first [group] (empty when the
 * expression has none, or the group took no part, as `groupValues` has it).
 */
internal class Match(val start: Int, val value: String, val group: String)

/** [regex] screened by [mayMatch] (see [Screened]). */
internal fun Regex.screenedBy(mayMatch: (String) -> Boolean): Screened = Screened(this, mayMatch)

/**
 * [regex] screened by [mayMatch], and searched only where it may start: at one of [firsts] (the code points a match can
 * begin with) or, ignoring case as the expression does, one of [firstLetters] (see [Screened.searched]).
 */
internal fun Regex.screenedBy(mayMatch: (String) -> Boolean, firsts: Set<Int>, firstLetters: Set<Char>): Screened {
    val others = firsts.joinToString("") { "\\x{${Integer.toHexString(it)}}" }
    val letters = firstLetters.joinToString("")
    val start = "(?=[$others]|(?i:[$letters]))"
    return Screened(this, mayMatch, Regex("$start(?:$pattern)", options))
}

/** [word] behind a [screen] that every match passes (see [Screened]). */
internal fun word(pattern: String, screen: (String) -> Boolean): Screened = word(pattern).screenedBy(screen)

/**
 * A screen that passes a text containing any of [literals], [ignoringCase] one character at a time: exactly what
 * `contains(literal, ignoreCase)` says, found faster (see [Literal]).
 */
internal fun anyOf(vararg literals: String, ignoringCase: Boolean = false): (String) -> Boolean {
    val wanted = literals.map { Literal(it, ignoringCase) }
    return { text -> wanted.any { it.isIn(text) } }
}

/**
 * The characters other than a letter's two cases that equal it ignoring case, one character at a time (as
 * `Char.equals(other, ignoreCase = true)` compares): dotted and dotless I, the long s and the Kelvin sign.
 */
private val OtherCases = mapOf('i' to "İı", 's' to "ſ", 'k' to "K")

/**
 * A [text] looked for as `contains(text, ignoringCase)` looks for it, found by searching only where one of the
 * characters its first one equals ([firsts]) stands, rather than comparing ignoring case at every place of a long text.
 */
internal class Literal(private val text: String, private val ignoringCase: Boolean) {
    /** Every character equal to the first one, ignoring case if asked. */
    val firsts: CharArray =
        text.first().let { first ->
            if (!ignoringCase) charArrayOf(first)
            else
                (listOf(first, first.lowercaseChar(), first.uppercaseChar()) +
                        OtherCases[first.lowercaseChar()].orEmpty().toList())
                    .distinct()
                    .toCharArray()
        }

    fun isIn(where: String): Boolean = firsts.any { first ->
        var at = where.indexOf(first)
        while (at >= 0 && !where.regionMatches(at, text, 0, text.length, ignoringCase)) {
            at = where.indexOf(first, at + 1)
        }
        at >= 0
    }
}

/** The first code points of [words] that are not letters: those a match of them may begin with, besides a letter. */
internal fun firstsOf(words: Collection<String>): Set<Int> =
    words.map { it.codePointAt(0) }.filterNot { Character.isLetter(it) }.toSet()

/** The first letters of [words], in lowercase. */
internal fun firstLettersOf(words: Collection<String>): Set<Char> =
    words.map { it.first() }.filter { it.isLetter() }.map { it.lowercaseChar() }.toSet()
