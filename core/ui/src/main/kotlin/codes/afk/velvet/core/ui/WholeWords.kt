package codes.afk.velvet.core.ui

import java.text.BreakIterator

private const val ELLIPSIS = "\u2026"

/**
 * This text with every word too wide for a line of [width] cut to fit it and ended with an ellipsis, so that laying it
 * out never breaks a line inside a word. A word may still go onto two lines where one can be broken (at its hyphen).
 * [widthOf] is how wide a run of text is drawn.
 */
internal fun String.wholeWords(width: Float, widthOf: (String) -> Float): String {
    val breaks = BreakIterator.getLineInstance().also { it.setText(this) }
    return buildString {
        var start = breaks.first()
        var end = breaks.next()
        while (end != BreakIterator.DONE) {
            // A run ends where a line may break: its trailing space hangs past the line and takes no room.
            val run = this@wholeWords.substring(start, end)
            val word = run.trimEnd()
            append(word.cutTo(width, widthOf)).append(run.substring(word.length))
            start = end
            end = breaks.next()
        }
    }
}

private fun String.cutTo(width: Float, widthOf: (String) -> Float): String {
    if (widthOf(this) <= width) return this
    val kept = (length - 1 downTo 1).firstOrNull { widthOf(take(it) + ELLIPSIS) <= width } ?: 0
    // Half of a character written as two would be drawn as a box.
    val whole = if (kept > 0 && this[kept - 1].isHighSurrogate()) kept - 1 else kept
    return take(whole) + ELLIPSIS
}
