package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.Stream

/**
 * The most of a stream's name, and of its file's name, that reading reads: its first [NAME_HEAD] and last [NAME_TAIL]
 * characters, many times what an add-on writes there.
 */
internal const val NAME_HEAD = 768
internal const val NAME_TAIL = 256

/**
 * The most of a stream's description that reading reads: its first [DESCRIPTION_HEAD] characters, where add-ons write
 * the release's name and quality, and its last [DESCRIPTION_TAIL], where they write its size, seeders and languages. A
 * description of an add-on can run to many kilobytes (a pack's every file, every language), and reading all of it with
 * every pattern cost seconds on a television; what matters is at its start and its end.
 */
internal const val DESCRIPTION_HEAD = 2_048
internal const val DESCRIPTION_TAIL = 512

/**
 * This stream as reading reads it: its name, description and file name cut to their start and end where they are longer
 * than reading reads ([NAME_HEAD], [DESCRIPTION_HEAD]); itself when none is.
 */
internal fun Stream.forReading(): Stream {
    val readName = name?.let { cut(it, NAME_HEAD, NAME_TAIL) }
    val readDescription = description?.let { cut(it, DESCRIPTION_HEAD, DESCRIPTION_TAIL) }
    val readFile = hints.filename?.let { cut(it, NAME_HEAD, NAME_TAIL) }
    return if (readName === name && readDescription === description && readFile === hints.filename) this
    else copy(name = readName, description = readDescription, hints = hints.copy(filename = readFile))
}

/**
 * [text] itself when it is at most [head] and [tail] long, else its first [head] and last [tail] characters on two
 * lines, never splitting a character written as two (an emoji).
 */
internal fun cut(text: String, head: Int, tail: Int): String {
    if (text.length <= head + tail) return text
    val end = if (Character.isHighSurrogate(text[head - 1])) head - 1 else head
    val from = text.length - tail
    val start = if (Character.isLowSurrogate(text[from])) from + 1 else from
    return lines(text.substring(0, end), text.substring(start))
}

/** The length of everything a stream says about itself, read or not: a trace says it. */
internal val Stream.chars: Int
    get() = (name?.length ?: 0) + (description?.length ?: 0) + (hints.filename?.length ?: 0)

/** What a stream says about itself: its name, its description and its file name. */
internal val Stream.text: String
    get() = lines(name, description, hints.filename)

/**
 * The [parts] that are there, a line each, as `listOfNotNull(...).joinToString("\n")` puts them, built at their size: a
 * stream's words are long, and a growing builder copied them over and again.
 */
internal fun lines(vararg parts: String?): String {
    var count = 0
    var length = 0
    for (part in parts) {
        if (part != null) {
            count++
            length += part.length
        }
    }
    if (count == 1) return parts.firstNotNullOf { it }
    val joined = StringBuilder(length + count)
    var first = true
    for (part in parts) {
        if (part == null) continue
        if (!first) joined.append('\n')
        joined.append(part)
        first = false
    }
    return joined.toString()
}
