package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackCapabilities
import kotlin.math.floor
import kotlin.math.min

/**
 * This order (the usual one, see [rankReleases]) fitted to the connection, run by run of releases on one [Footing]:
 * equal in whether their size can be the video's, whether they can start at once, whether they play here and whether
 * they state a size (see [FitOrder]). Unchanged while the speed is unknown.
 *
 * The stated size is part of it because a release that states none has no known bitrate, and an unknown bitrate fits:
 * in one run with the others, it would be put before every one that doesn't fit. So is a size too small: it fits any
 * speed.
 *
 * A run of releases that [may need a download][Described.mayNeedDownload] (nothing says whether they are ready, and
 * their add-on plays through a debrid service) keeps its order whatever the speed: such add-ons list the ready releases
 * first, so the add-on's order is the only sign of which are ready, and fitting it could start one the service must
 * download first, which doesn't play. Even only moving the ones that don't fit to the end could: when none of the ready
 * ones fits, the first that does would be one listed after them. A plain add-on's releases, whose readiness is unknown
 * too but which all play, are fitted as any.
 */
internal fun List<Ranked>.fittedTo(viewing: Viewing, device: PlaybackCapabilities): List<Ranked> {
    val speed = viewing.speedBps ?: return this
    val order = FitOrder(speed, viewing, device)
    val result = ArrayList<Ranked>(size)
    var start = 0
    while (start < size) {
        var end = start + 1
        while (end < size && this[end].run == this[start].run) end++
        val run = subList(start, end)
        result += if (run.first().described.mayNeedDownload) run else order.of(run)
        start = end
    }
    return result
}

private val Ranked.run: Pair<Footing, Boolean>
    get() = described.footing to described.mayNeedDownload

/**
 * A release with what fitting it to the connection weighs: how this screen shows it, and which version it is. Its cut
 * and languages are read from its words only when an ordering comes to them, which only a tie before them makes it do.
 */
private class Candidate(
    val ranked: Ranked,
    /** Its height as the screen shows it: never taller than the screen; null when it doesn't say. */
    val shownHeight: Int?,
    /** Taller than the screen: it shows what one of the screen's height shows, and costs more to decode. */
    val tallerThanScreen: Boolean,
    /** Its dynamic range as the device shows it, best first: Dolby Vision, HDR10+, HDR10, then standard. */
    val range: Int,
    /** The viewer's audio languages, which it may lack. */
    private val languages: List<String>,
) {
    val bitrate: Long?
        get() = ranked.described.release.bitrateBps

    val edition: Edition?
        get() = ranked.described.reading.edition

    val lacksLanguage: Boolean
        get() = ranked.described.reading.spoken.lacks(languages)
}

/**
 * How one run of releases, in the usual order, is fitted to a connection that sustains [speedBps]. Speed only takes
 * candidates away: it never puts a lower release before a higher one that also fits, and never lowers quality beyond
 * what this device can show and the connection forces.
 * - When every release fits, or the first one does, the order stands, and those that don't fit go last.
 * - When the first doesn't fit, the fitting ones come first, ordered to keep what this screen shows of it: the
 *   preferred quality, with heights above the screen's counting as the screen's (a 4K release shows a 1080p phone no
 *   more than a 1080p one does); then the dynamic range as the device shows it, and the height, each counting as kept
 *   when it is at least the first's; then the first's edition, the viewer's audio language, one no taller than the
 *   screen before one taller (on a 1080p phone a 2160p release shows what a 1080p one does, for more battery and heat),
 *   and the highest bitrate (a better encode of the same height before a starved one).
 * - Those that don't fit come after, as when none fits, nearness first: those at or under the full speed (they play,
 *   with little headroom), kept as the fitting ones are; then those over it, in steps of 15 % of the speed over, the
 *   nearest step first and, within a step, those keeping the first's dynamic range, then the smaller overshoot. So a
 *   Dolby Vision release at twice the speed never beats an HDR10 one 10 % over, while within a step the Dolby Vision
 *   one still wins. Never simply the lowest bitrate.
 */
internal class FitOrder(
    private val speedBps: Long,
    private val viewing: Viewing,
    private val device: PlaybackCapabilities,
) {
    private val screen: Int? = device.screenHeight()

    fun of(run: List<Ranked>): List<Ranked> {
        if (run.all { fits(it) }) return run
        val candidates = run.map(::candidateOf)
        val first = candidates.first()
        return if (fits(first.ranked)) {
            val (fitting, over) = candidates.partition { fits(it.ranked) }
            (fitting + nearestTo(first, over)).map { it.ranked }
        } else {
            keepingMostOf(first, candidates)
        }
    }

    /**
     * [releases], in their usual order, fitted to keep most of [kept] (a release that is not among them: the one
     * playing, when the player steps down from it): the fitting ones first, ordered as when the first of a run doesn't
     * fit, then the rest, nearness first.
     */
    fun around(kept: Ranked, releases: List<Ranked>): List<Ranked> =
        keepingMostOf(candidateOf(kept), releases.map(::candidateOf))

    private fun keepingMostOf(first: Candidate, candidates: List<Candidate>): List<Ranked> {
        val (fitting, over) = candidates.partition { fits(it.ranked) }
        return (fitting.sortedWith(keeping(first)) + nearestTo(first, over)).map { it.ranked }
    }

    /** Releases that don't fit: those at or under the full speed, kept as the fitting ones are; then the nearest. */
    private fun nearestTo(first: Candidate, over: List<Candidate>): List<Candidate> {
        val (under, beyond) = over.partition { it.needs <= speedBps }
        return under.sortedWith(keeping(first)) + beyond.sortedWith(nearest(first))
    }

    private fun fits(ranked: Ranked): Boolean = fitsConnection(ranked.described.release.bitrateBps, speedBps)

    private fun candidateOf(ranked: Ranked): Candidate {
        val described = ranked.described
        val height = described.traits.resolution?.height
        return Candidate(
            ranked = ranked,
            shownHeight = height?.let { screen?.let { lines -> min(it, lines) } ?: it },
            tallerThanScreen = height != null && screen != null && height > screen,
            range = shownRangeOf(described.traits, device)?.ordinal ?: DynamicRange.entries.size,
            languages = viewing.audioLanguages,
        )
    }

    private fun keeping(first: Candidate): Comparator<Candidate> =
        compareBy(
            { distanceFrom(viewing.quality, it.shownHeight) },
            { rangeLost(it, first) },
            { heightLost(it, first) },
            { it.edition != first.edition },
            { it.lacksLanguage },
            { it.tallerThanScreen },
            { highestFirst(it.bitrate) },
        )

    /** Releases over the full speed: the nearest step of overshoot first, then the first's dynamic range kept. */
    private fun nearest(first: Candidate): Comparator<Candidate> =
        compareBy({ overshootStep(it) }, { rangeLost(it, first) }, { it.needs - speedBps })

    /** How far over the speed [candidate] is, in steps of [OVERSHOOT_STEP] of it: 0 up to 15 % over, 1 up to 30 %. */
    private fun overshootStep(candidate: Candidate): Int =
        floor((candidate.needs - speedBps) / (speedBps * OVERSHOOT_STEP)).toInt()
}

/**
 * The difference in bitrate that counts, as a share: when no release fits, overshoots within 15 % of each other count
 * as one (a release that keeps the first's dynamic range wins over a slightly smaller one that loses it; beyond,
 * nearness wins); and a release is lighter enough to step down to only by at least this much (see [lighterRelease]).
 */
internal const val OVERSHOOT_STEP = 0.15

/** What a release that doesn't fit needs: it always says, as one whose bitrate is unknown fits. */
private val Candidate.needs: Long
    get() = bitrate ?: 0

private fun rangeLost(candidate: Candidate, first: Candidate): Int = (candidate.range - first.range).coerceAtLeast(0)

private fun heightLost(candidate: Candidate, first: Candidate): Int =
    ((first.shownHeight ?: 0) - (candidate.shownHeight ?: 0)).coerceAtLeast(0)

/** A key that sorts the highest bitrate first and an unknown one after every known one. */
private fun highestFirst(bitrate: Long?): Long = bitrate?.let { -it } ?: 1
