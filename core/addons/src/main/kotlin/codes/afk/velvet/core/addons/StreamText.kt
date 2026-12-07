package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.Stream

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
