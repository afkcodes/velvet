package codes.afk.velvet.core.designsystem.icon

/**
 * One mark of a Hanji drawing, on Hanji's 24 x 24 grid: a path [Stroke]d with round caps and joins, or filled ([Fill],
 * nonzero; [EvenOdd]). The drawings themselves are generated (`HanjiOutlines`, `HanjiSolids`) from Hanji's sources.
 */
internal sealed class Mark(val path: String) {
    /** A line [width] wide on the grid: Hanji's [HANJI_LINE] unless the drawing says otherwise. */
    class Stroke(path: String, val width: Float = HANJI_LINE) : Mark(path)

    class Fill(path: String) : Mark(path)

    class EvenOdd(path: String) : Mark(path)
}

/** The width of Hanji's lines on its 24 grid. */
internal const val HANJI_LINE = 1.5f
