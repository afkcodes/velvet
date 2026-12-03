package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.SeenPlaceholders
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.data.forPlay
import codes.afk.velvet.core.data.without
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.ui.fileSizeOf
import codes.afk.velvet.core.ui.label
import codes.afk.velvet.core.ui.qualityBadges
import codes.afk.velvet.core.ui.releaseBadges
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** A filter of the sources: every release, or those of one resolution. */
internal sealed interface SourceFilter {
    data object All : SourceFilter

    data class Only(val resolution: Resolution) : SourceFilter
}

private fun SourceFilter.admits(release: Release): Boolean =
    when (this) {
        SourceFilter.All -> true
        is SourceFilter.Only -> release.quality.resolution == resolution
    }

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

/** A release's row key: the add-on's key (a hash, never its address) and its place in the add-on's answer. */
internal val Release.key: String
    get() = "${addon.key.value}/$position"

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
): SourcesContent {
    val answered = sources?.results?.sources?.answered ?: return SourcesContent.Searching
    val notices =
        answered
            .filter { it.outcome is Outcome.Failure }
            .map { "No answer from ${it.addon.manifest.name}" }
            .toImmutableList()
    return when {
        sources.releases.isNotEmpty() -> found(sources, filter, notices, pick)
        !sources.isComplete -> SourcesContent.Searching
        answered.isNotEmpty() && notices.size == answered.size -> SourcesContent.Failed(notices)
        else -> SourcesContent.NoneFound(notices)
    }
}

private fun found(
    sources: VideoSources,
    filter: SourceFilter,
    notices: ImmutableList<String>,
    pick: String?,
): SourcesContent.Found {
    val releases = sources.releases
    val byResolution = releases.groupingBy { it.quality.resolution }.eachCount()
    val offered = Resolution.entries.filter { (byResolution[it] ?: 0) > 0 }
    val shown = if (filter is SourceFilter.Only && filter.resolution !in offered) SourceFilter.All else filter
    // With one resolution the filters would only repeat the list: there are none.
    val filters =
        if (offered.size < 2) {
            emptyList()
        } else {
            listOf(SourceFilterUi(SourceFilter.All, ALL, releases.size, shown == SourceFilter.All)) +
                offered.map {
                    val only = SourceFilter.Only(it)
                    SourceFilterUi(only, it.label, byResolution.getValue(it), shown == only)
                }
        }
    val rows =
        releases
            .filter { shown.admits(it) }
            .map { release -> rowOf(release, isPick = release.key == pick, sources.speedBps) }
    return SourcesContent.Found(
        found = releases.size,
        filters = filters.toImmutableList(),
        rows = rows.toImmutableList(),
        notices = notices,
        isSearching = !sources.isComplete,
    )
}

private const val ALL = "All"

/**
 * What a release that may stall says of it: the megabits a second it needs and the connection gives, about. Only a
 * release that needs more than the connection gives says it: one within the speed but without the headroom ranking
 * wants (see `fitsConnection`) is only ranked after those with it, as "needs 21, gives 25" would read as a
 * contradiction.
 */
private fun stallOf(bitrateBps: Long?, speedBps: Long?): SourceStall? {
    if (bitrateBps == null || speedBps == null || bitrateBps <= speedBps) return null
    return SourceStall(needsMbps = aboutMegabits(bitrateBps), givesMbps = aboutMegabits(speedBps))
}

private const val BITS_PER_MEGABIT = 1_000_000.0

/** A rate in whole megabits a second, at least 1: "about 25" says enough, and "about 0" would say nothing. */
private fun aboutMegabits(bitsPerSecond: Long): Int = (bitsPerSecond / BITS_PER_MEGABIT).roundToInt().coerceAtLeast(1)

private fun rowOf(release: Release, isPick: Boolean, speedBps: Long?): SourceRowUi {
    val status =
        when (release.availability.cached) {
            true -> SourceStatus.Ready
            false -> SourceStatus.NotCached
            null -> SourceStatus.Unknown
        }
    val service = release.availability.service?.takeIf { status == SourceStatus.Ready }?.let(::serviceName)
    return SourceRowUi(
        key = release.key,
        badges = releaseBadges(release.quality),
        size = fileSizeOf(release.sizeBytes),
        name = release.name,
        status = status,
        via = service ?: release.addon.manifest.name,
        isPick = isPick,
        stall = stallOf(release.bitrateBps, speedBps),
    )
}

/** How the services AIOStreams names (`realdebrid`) are written; one not listed is its name with a capital. */
private val ServiceNames =
    mapOf(
        "realdebrid" to "RealDebrid",
        "alldebrid" to "AllDebrid",
        "premiumize" to "Premiumize",
        "torbox" to "TorBox",
        "debridlink" to "Debrid-Link",
        "easydebrid" to "EasyDebrid",
        "offcloud" to "Offcloud",
        "pikpak" to "PikPak",
        "putio" to "Put.io",
        "seedr" to "Seedr",
        "easynews" to "Easynews",
    )

internal fun serviceName(service: String): String =
    ServiceNames[service.lowercase(Locale.ROOT)] ?: service.replaceFirstChar { it.titlecase(Locale.ROOT) }
