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
 */
internal class Screened(val regex: Regex, private val mayMatch: (String) -> Boolean) {
    init {
        synchronized(made) { made += this }
    }

    fun containsMatchIn(text: String): Boolean = mayMatch(text) && regex.containsMatchIn(text)

    fun find(text: String): MatchResult? = if (mayMatch(text)) regex.find(text) else null

    fun findAll(text: String): Sequence<MatchResult> = if (mayMatch(text)) regex.findAll(text) else emptySequence()

    fun replace(text: String, replacement: String): String =
        if (mayMatch(text)) regex.replace(text, replacement) else text

    companion object {
        private val made = mutableListOf<Screened>()

        /** Every screened expression made so far: the tests hold each screen to its expression. */
        val all: List<Screened>
            get() = synchronized(made) { made.toList() }
    }
}

/** [regex] screened by [mayMatch] (see [Screened]). */
internal fun Regex.screenedBy(mayMatch: (String) -> Boolean): Screened = Screened(this, mayMatch)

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
