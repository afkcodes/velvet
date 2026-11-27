package codes.afk.velvet.core.playback

import kotlin.math.min

/**
 * What the counted samples of one video agree its bars are. Zooming into a film is the risky way, so it takes several
 * samples agreeing; zooming back out is the safe way, so it takes one.
 *
 * Every counted sample bounds the bars from above: a frame's black band at an edge is the film's bar, or larger where
 * the picture is dark there, never smaller. So a round of samples (the first frame, a seek, a new frame shape each
 * start one) holds its most conservative bars, the smallest seen at each edge, and settles once [AGREEING] samples
 * whose picture starts sharply ([PictureSample.Counted.sharp]) agree with them. A sample whose edge is not sharp still
 * bounds the bars: a line of subtitles burned into a bar keeps them from settling past it. A round that never gets
 * there settles nothing, and while nothing has settled the bars are unknown. Once bars have settled, a later round can
 * only make them smaller: when it settles, and at once whenever one of its samples sees picture inside them (an IMAX
 * scene in a scope film), so a picture once seen is never zoomed past.
 *
 * Not thread-safe: the main thread only.
 */
internal class BarsConsensus {
    private val sharp = mutableListOf<Bars>()
    private var least: Bars? = null

    /** The bars settled on; null while unknown. */
    var settled: Bars? = null
        private set

    /** Forgets everything: new media, or a frame of another shape. */
    fun reset() {
        newRound()
        settled = null
    }

    /** A new round of samples begins; what has settled stays. */
    fun newRound() {
        sharp.clear()
        least = null
    }

    /** Adds a counted sample to the round. True once the round has settled, and it needs no more. */
    fun add(sample: PictureSample.Counted): Boolean {
        val bars = sample.bars
        settled?.let { if (narrower(bars, it)) settled = smallest(it, bars) }
        val least = least?.let { smallest(it, bars) } ?: bars
        this.least = least
        if (sample.sharp) sharp += bars
        if (sharp.count { agrees(it, least) } < AGREEING) return false
        settled = settled?.let { smallest(it, least) } ?: least
        return true
    }

    private companion object {
        /** Samples that settle a round: three, as decided for the feature. */
        const val AGREEING = 3

        /**
         * Two samples agree when no edge differs by more than 1.5 % of the frame. A copy 108 lines tall places an edge
         * within a line either way (scaling blends the line it falls in), 0.9 %; this allows that and little more.
         */
        const val AGREE_WITHIN = .015f

        fun smallest(a: Bars, b: Bars) =
            Bars(min(a.top, b.top), min(a.bottom, b.bottom), min(a.left, b.left), min(a.right, b.right))

        /** Whether [bars] agree with [least], which is no larger at any edge. */
        fun agrees(bars: Bars, least: Bars) =
            bars.top - least.top <= AGREE_WITHIN &&
                bars.bottom - least.bottom <= AGREE_WITHIN &&
                bars.left - least.left <= AGREE_WITHIN &&
                bars.right - least.right <= AGREE_WITHIN

        /** Whether [sample] sees picture inside [settled] at any edge. */
        fun narrower(sample: Bars, settled: Bars) =
            sample.top < settled.top - AGREE_WITHIN ||
                sample.bottom < settled.bottom - AGREE_WITHIN ||
                sample.left < settled.left - AGREE_WITHIN ||
                sample.right < settled.right - AGREE_WITHIN
    }
}
