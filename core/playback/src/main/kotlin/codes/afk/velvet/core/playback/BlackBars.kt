package codes.afk.velvet.core.playback

import kotlin.math.max

/**
 * Bars in the file itself: the uniform black bands a film was encoded with around its picture, each a fraction of the
 * frame's height ([top], [bottom]) or width ([left], [right]).
 */
internal data class Bars(val top: Float, val bottom: Float, val left: Float, val right: Float) {
    /** The part of the frame inside them. */
    fun area(): PictureArea = PictureArea(left, top, 1f - right, 1f - bottom)
}

/** What one small copy of the frame on screen came to. */
internal sealed interface PictureSample {
    /**
     * The frame was measured: its [bars], and whether its picture starts [sharp]ly where each of them ends. Bars that
     * do not end sharply (a dark sky fading into one, a line of subtitles burned into one) are only as large as they
     * could be: the bars are no larger, and may be smaller.
     */
    data class Counted(val bars: Bars, val sharp: Boolean) : PictureSample

    /** The frame shows too little to judge its bars by: a fade, a dark scene, a title on black. */
    data object Skipped : PictureSample

    /** No frame to copy yet, or the surface went while it was copied. */
    data object NotYet : PictureSample

    /** The platform will not copy this picture (protected content, some HDR and Dolby Vision paths). */
    data object Unreadable : PictureSample
}

/**
 * Measures the black bars of small copies of a frame, [width] by [height] pixels in ARGB, row by row. It keeps its
 * counts per row and column between copies, so measuring allocates nothing but the answer. One copy at a time.
 *
 * A bar is a band at an edge whose every line is black (bar to bar, a few specks of noise allowed). A copy counts only
 * when what is left looks like a picture: at least half the frame each way and lit over a good part of it. Fades, dark
 * scenes and titles on black are skipped rather than read as bars. A counted copy says whether the picture starts
 * sharply where each bar ends ([PictureSample.Counted.sharp]).
 */
internal class BarMeter(private val width: Int, private val height: Int) {
    private val litInRow = IntArray(height)
    private val litInColumn = IntArray(width)

    fun measure(pixels: IntArray): PictureSample {
        countLit(pixels)
        val top = bar(litInRow, specksOf(width), fromEnd = false)
        val bottom = bar(litInRow, specksOf(width), fromEnd = true)
        val left = bar(litInColumn, specksOf(height), fromEnd = false)
        val right = bar(litInColumn, specksOf(height), fromEnd = true)
        val pictureWidth = width - left - right
        val pictureHeight = height - top - bottom
        if (!looksLikePicture(top, bottom, pictureWidth, pictureHeight)) return PictureSample.Skipped
        val sharp =
            sharpEdge(litInRow, top, step = 1, pictureWidth) &&
                sharpEdge(litInRow, height - 1 - bottom, step = -1, pictureWidth) &&
                sharpEdge(litInColumn, left, step = 1, pictureHeight) &&
                sharpEdge(litInColumn, width - 1 - right, step = -1, pictureHeight)
        return PictureSample.Counted(
            Bars(
                top = top.toFloat() / height,
                bottom = bottom.toFloat() / height,
                left = left.toFloat() / width,
                right = right.toFloat() / width,
            ),
            sharp,
        )
    }

    /**
     * Whether what the bars leave, from line [top] to [bottom] lines before the foot and [pictureWidth] by
     * [pictureHeight], is a picture to judge them by: half the frame each way at least, and lit over a good part.
     */
    private fun looksLikePicture(top: Int, bottom: Int, pictureWidth: Int, pictureHeight: Int): Boolean =
        pictureWidth >= width * MIN_PICTURE &&
            pictureHeight >= height * MIN_PICTURE &&
            litBetween(top, height - bottom) >= pictureWidth * pictureHeight * MIN_LIT

    /** Counts the pixels brighter than black in every row and column, in one pass. */
    private fun countLit(pixels: IntArray) {
        litInRow.fill(0)
        litInColumn.fill(0)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (luma(pixels[row + x]) > BLACK_LUMA) {
                    litInRow[y]++
                    litInColumn[x]++
                }
            }
        }
    }

    /** The lit pixels of the rows from [first] up to [end]. */
    private fun litBetween(first: Int, end: Int): Int {
        var lit = 0
        for (y in first until end) lit += litInRow[y]
        return lit
    }

    /**
     * Whether the picture starts sharply at [edge], the first line inside a bar (or the frame's own edge, which needs
     * nothing), going inwards by [step]: that line or the next lights at least [EDGE_LIT] of [across]. The next counts
     * too because scaling the frame down blends the line where the bar ends into its picture.
     */
    private fun sharpEdge(lit: IntArray, edge: Int, step: Int, across: Int): Boolean {
        val atFrameEdge = edge == 0 || edge == lit.size - 1
        if (atFrameEdge) return true
        val next = (edge + step).coerceIn(0, lit.size - 1)
        return max(lit[edge], lit[next]) >= across * EDGE_LIT
    }

    private companion object {
        /**
         * Brighter than this (of 255) is not black. A bar is encoded at video black (Y′ 16, which the copy makes 0) and
         * noise or dither lifts it a few levels; bars mastered dark grey (Y′ up to about 28, from old telecines and
         * DVDs) come to about 14. 16 takes both, about 6 % of full scale, and nothing brighter.
         */
        const val BLACK_LUMA = 16

        /**
         * A line is a bar's while at most 2 % of its pixels are lit: compression specks and a small logo in a bar light
         * a few, a line of picture or of burned-in subtitles far more.
         */
        const val SPECKS = .02f

        /**
         * A bar thinner than 2 % of the frame is left alone: encoders pad frames by a few lines, and a 1.85:1 film at
         * 16:9 has bars of 1.9 %. Removing them would zoom the picture by as little, which nobody would see.
         */
        const val MIN_BAR = .02f

        /** The picture is at least half the frame each way: anything less is a dark scene with a lit middle. */
        const val MIN_PICTURE = .5f

        /**
         * At least a third of the picture is lit: a title or credits on black light under a tenth of it, a fade less,
         * an ordinary scene, even a dim one, most of it.
         */
        const val MIN_LIT = 1f / 3f

        /**
         * Where a bar ends sharply, the picture's first line lights at least a quarter of its pixels: a real edge. A
         * dark sky fading into a bar lights a few (and makes the bar look larger than it is), a line of subtitles in
         * one a tenth or so.
         */
        const val EDGE_LIT = .25f

        fun specksOf(across: Int): Int = (across * SPECKS).toInt()

        /** An ARGB pixel's channels: red from bit 16, green from bit 8, blue from bit 0, a byte each. */
        const val RED_AT = 16
        const val GREEN_AT = 8
        const val CHANNEL = 0xFF

        /** Rec. 709's luma weights (.2126, .7152, .0722) in 256ths, which sum to 256. */
        const val RED_WEIGHT = 54
        const val GREEN_WEIGHT = 183
        const val BLUE_WEIGHT = 19
        const val WEIGHTS_SHIFT = 8

        /** Rec. 709 luma of an ARGB pixel, 0 to 255, in integers. */
        fun luma(pixel: Int): Int {
            val red = pixel shr RED_AT and CHANNEL
            val green = pixel shr GREEN_AT and CHANNEL
            val blue = pixel and CHANNEL
            return (RED_WEIGHT * red + GREEN_WEIGHT * green + BLUE_WEIGHT * blue) shr WEIGHTS_SHIFT
        }

        /**
         * How many lines from the start of [lit] (or its end, [fromEnd]) are a bar's: at most [specks] lit pixels each.
         * Fewer than [MIN_BAR] of them are no bar at all.
         */
        fun bar(lit: IntArray, specks: Int, fromEnd: Boolean): Int {
            var lines = 0
            while (lines < lit.size && lit[if (fromEnd) lit.size - 1 - lines else lines] <= specks) lines++
            return if (lines < lit.size * MIN_BAR) 0 else lines
        }
    }
}
