package codes.afk.velvet.core.addons.protocol

/**
 * Steps through JSON text to find where values stand without reading them: the members of an object, the elements of an
 * array. Nothing is allocated, so a series' episodes, the bulk of its detail, can be stepped over, counted, picked from
 * or left out for a small part of what decoding them costs (`MetaReadingCostTest`).
 *
 * Positions are indices into the text; a value's span runs from its first character to just past its last. The text is
 * taken to be well formed: the decoder that reads the parts says what is wrong with them. Text that ends early stops
 * the stepping, and an index of -1 says so.
 */
internal object JsonSpans {
    /** The first index at or after [from] that is not JSON whitespace; the text's length when there is none. */
    fun skipSpace(json: String, from: Int): Int {
        var i = from
        while (i < json.length && json[i].isJsonSpace()) i++
        return i
    }

    /**
     * The index just past the value that starts at [start] (an object, array, string or literal); -1 if it never ends.
     */
    fun valueEnd(json: String, start: Int): Int =
        when (if (start in 0..<json.length) json[start] else null) {
            null -> -1
            '"' -> stringEnd(json, start)
            '{',
            '[' -> containerEnd(json, start)
            else -> literalEnd(json, start)
        }

    /**
     * Calls [visit] with each member of the object whose `{` is at [start]: where its key's characters stand (inside
     * the quotes) and where its value starts and ends. Stops when [visit] returns false.
     */
    inline fun forEachMember(
        json: String,
        start: Int,
        visit: (keyStart: Int, keyEnd: Int, valueStart: Int, valueEnd: Int) -> Boolean,
    ) {
        var i = skipSpace(json, start + 1)
        while (charIs(json, i, '"')) {
            val keyEnd = stringEnd(json, i)
            val valueStart = if (keyEnd < 0) -1 else valueAfterColon(json, keyEnd)
            val valueEnd = if (valueStart < 0) -1 else valueEnd(json, valueStart)
            val goOn = valueEnd >= 0 && visit(i + 1, keyEnd - 1, valueStart, valueEnd)
            i = if (goOn) nextAfterComma(json, valueEnd) else -1
        }
    }

    /** Calls [visit] with where each element of the array whose `[` is at [start] starts and ends; false stops. */
    inline fun forEachElement(json: String, start: Int, visit: (valueStart: Int, valueEnd: Int) -> Boolean) {
        var i = skipSpace(json, start + 1)
        while (i >= 0 && i < json.length && json[i] != ']') {
            val end = valueEnd(json, i)
            i = if (end >= 0 && visit(i, end)) nextAfterComma(json, end) else -1
        }
    }

    /** Where the value of member [key] of the object whose `{` is at [start] stands; null when it has none. */
    fun member(json: String, start: Int, key: String): IntRange? {
        var found: IntRange? = null
        forEachMember(json, start) { keyStart, keyEnd, valueStart, valueEnd ->
            if (isText(json, keyStart, keyEnd, key)) found = valueStart until valueEnd
            found == null
        }
        return found
    }

    /** Whether the characters from [start] to [end] are exactly [text] (a key, or a string's content, unescaped). */
    fun isText(json: String, start: Int, end: Int, text: String): Boolean =
        end - start == text.length && json.regionMatches(start, text, 0, text.length)

    /** The index just past the string whose opening quote is at [start]; -1 if it never closes. */
    fun stringEnd(json: String, start: Int): Int {
        var i = start + 1
        while (i < json.length && json[i] != '"') i += if (json[i] == '\\') 2 else 1
        return if (i < json.length) i + 1 else -1
    }

    /** Where the value after the key that ends at [keyEnd] starts, past its colon; -1 when there is no colon. */
    fun valueAfterColon(json: String, keyEnd: Int): Int {
        val colon = skipSpace(json, keyEnd)
        return if (charIs(json, colon, ':')) skipSpace(json, colon + 1) else -1
    }

    /** Where the next member or element starts after a value that ends at [end]; -1 when that value was the last. */
    fun nextAfterComma(json: String, end: Int): Int {
        val comma = skipSpace(json, end)
        return if (charIs(json, comma, ',')) skipSpace(json, comma + 1) else -1
    }

    private fun containerEnd(json: String, start: Int): Int {
        var depth = 0
        var i = start
        var end = -1
        while (i < json.length && end < 0) {
            if (json[i] == '"') {
                val next = stringEnd(json, i)
                // A string that never closes ends the text without closing the container.
                i = if (next < 0) json.length else next
            } else {
                depth += json[i].depthChange()
                if (depth == 0) end = i + 1
                i++
            }
        }
        return end
    }

    private fun literalEnd(json: String, start: Int): Int {
        var i = start
        while (i < json.length && json[i] !in LITERAL_ENDS && !json[i].isJsonSpace()) i++
        return i
    }
}

/** The whole number the value at [span] is (`3`, `-1`); null for anything else, a fraction or a string among them. */
internal fun jsonIntAt(json: String, span: IntRange): Int? {
    val negative = json[span.first] == '-'
    var i = if (negative) span.first + 1 else span.first
    var value = 0
    while (i <= span.last && json[i] in '0'..'9') {
        value = value * DECIMAL_BASE + (json[i] - '0')
        i++
    }
    val digits = i - span.first - (if (negative) 1 else 0)
    return if (i > span.last && digits in 1..MAX_INT_DIGITS) (if (negative) -value else value) else null
}

/** Whether the value at [span] is a string whose characters are exactly [text]. */
internal fun isJsonString(json: String, span: IntRange, text: String): Boolean =
    json[span.first] == '"' && JsonSpans.isText(json, span.first + 1, span.last, text)

/** Whether [json] has [char] at [index] (and has an [index] at all). */
internal fun charIs(json: String, index: Int, char: Char): Boolean =
    index >= 0 && index < json.length && json[index] == char

/** How much this character opens (an object or an array) or closes. */
private fun Char.depthChange(): Int =
    when (this) {
        '{',
        '[' -> 1
        '}',
        ']' -> -1
        else -> 0
    }

private fun Char.isJsonSpace(): Boolean = this == ' ' || this == '\n' || this == '\r' || this == '\t'

/** Digits an [Int] can always hold. */
private const val MAX_INT_DIGITS = 9
private const val DECIMAL_BASE = 10
private const val LITERAL_ENDS = ",]}"
