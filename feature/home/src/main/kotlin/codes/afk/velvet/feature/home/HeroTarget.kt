package codes.afk.velvet.feature.home

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.ContinueCardModel

/** How many titles the phone's hero pager holds. */
internal const val PAGER_SIZE = 5

/** The phone's pager takes its titles from this many rows, in turn. */
private const val PAGER_ROWS = 2

/** What the hero is about: a title being resumed, or a title from a catalog row. */
internal sealed interface HeroTarget {
    val type: ContentType
    val id: String

    data class Resume(val card: ContinueCardModel) : HeroTarget {
        override val type: ContentType = card.type
        override val id: String = card.titleId
    }

    /**
     * [eyebrow] says where the title is ("#1 in Popular Movies"), for a hero nobody focused. [resume] is what of it is
     * being watched, if anything: its Play button then resumes.
     */
    data class Title(val title: MetaPreview, val eyebrow: String? = null, val resume: ContinueCardModel? = null) :
        HeroTarget {
        override val type: ContentType = title.type
        override val id: String = title.id
    }
}

/**
 * What the phone's pager shows: the first titles of the first two rows in turn (#1 of each, then #2 of each), each
 * once, [PAGER_SIZE] in all, each saying where it ranks. A title that is being watched keeps its place and resumes.
 * With no catalog to rank from (every catalog failed), the pager holds what is being watched instead.
 */
internal fun pagerTargets(content: HomeContent): List<HeroTarget> {
    val loaded = content as? HomeContent.Loaded ?: return emptyList()
    return if (loaded.rows.none { it.titles.isNotEmpty() }) {
        loaded.continueWatching.distinctBy { it.titleId }.take(PAGER_SIZE).map { HeroTarget.Resume(it) }
    } else {
        rankedTargets(loaded)
    }
}

/** The first titles of the first two rows in turn, each once, each saying where it ranks. */
private fun rankedTargets(loaded: HomeContent.Loaded): List<HeroTarget> {
    val rows = loaded.rows.filter { it.titles.isNotEmpty() }.take(PAGER_ROWS)
    val deepest = rows.maxOfOrNull { it.titles.size } ?: 0
    val resumes = loaded.continueWatching.associateBy { it.titleId }
    val seen = mutableSetOf<String>()
    return (0 until deepest)
        .asSequence()
        .flatMap { rank -> rows.mapNotNull { row -> row.titles.getOrNull(rank)?.let { Triple(rank, row, it) } } }
        .filter { (_, _, title) -> seen.add(title.id) }
        .take(PAGER_SIZE)
        .map { (rank, row, title) ->
            HeroTarget.Title(title, eyebrow = "#${rank + 1} in ${row.heading}", resume = resumes[title.id])
        }
        .toList()
}

/** What the TV's hero is about while nothing has focus: the first thing to continue, else #1 of the first row. */
internal fun restingTarget(content: HomeContent): HeroTarget? {
    val loaded = content as? HomeContent.Loaded ?: return null
    val resume = loaded.continueWatching.firstOrNull()?.let { HeroTarget.Resume(it) }
    val row = loaded.rows.firstOrNull { it.titles.isNotEmpty() }
    return resume ?: row?.titles?.firstOrNull()?.let { HeroTarget.Title(it, eyebrow = "#1 in ${row.heading}") }
}
