package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.data.SeenPlaceholders
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.data.forPlay
import codes.afk.velvet.core.data.without
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.ui.qualityBadges
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.core.ui.sources.SourceMarks
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.core.ui.sources.key
import codes.afk.velvet.core.ui.sources.sourcesContentOf
import kotlinx.collections.immutable.ImmutableList

/**
 * What is known so far about the releases of [videoId]: the add-ons' [results] (null until the first answers), their
 * playable [releases] best first (see `rankReleases`), the best they offer ([summary], with captions once an add-on
 * offers subtitles), null while nothing playable has arrived, the connection's usual speed they were ranked for
 * ([speedBps], null while it is unknown), and which of them opened only a placeholder clip ([placeholders]).
 */
internal data class VideoSources(
    val videoId: String,
    val results: StreamResults?,
    val releases: List<Release>,
    val summary: QualitySummary?,
    val speedBps: Long? = null,
    val placeholders: SeenPlaceholders = SeenPlaceholders.None,
) {
    /** True once every add-on has answered or timed out. */
    val isComplete: Boolean
        get() = results?.sources?.isComplete == true

    /** Whether Play can decide: it has a release that isn't a placeholder, or it knows no other comes. */
    val isDecided: Boolean
        get() = releases.without(placeholders).isNotEmpty() || isComplete

    /** What Play chooses among, best first: passing over the placeholders. */
    val forPlay: List<Release>
        get() = releases.forPlay(placeholders)

    /** The release of the row [key], if it is still in the list. */
    fun release(key: String): Release? = releases.firstOrNull { it.key == key }
}

/** The quality badges of the video (see [qualityBadges]): the best its releases offer, and CC for subtitles. */
internal fun badgesOf(sources: VideoSources?): ImmutableList<String> = qualityBadges(sources?.summary)

/**
 * The list of sources for [sources], showing [filter]'s rows, the row [pick] (a row key) marked as what Play picks: the
 * first, unless Play passes it over. A filter whose resolution is no longer offered shows every release instead.
 */
internal fun sourcesContentOf(
    sources: VideoSources?,
    filter: SourceFilter,
    pick: String? = sources?.forPlay?.firstOrNull()?.key,
): SourcesContent =
    sourcesContentOf(
        sources?.results?.sources,
        sources?.releases.orEmpty(),
        filter,
        SourceMarks(pick = pick, speedBps = sources?.speedBps),
    )
