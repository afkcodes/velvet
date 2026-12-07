package codes.afk.velvet.core.ui.sources

import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.releaseSourceOf
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.ui.fileSizeOf
import codes.afk.velvet.core.ui.label
import codes.afk.velvet.core.ui.releaseBadges
import codes.afk.velvet.core.ui.releaseLine
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A release's row key: the add-on's key (a hash, never its address) and its place in the add-on's answer. */
public val Release.key: String
    get() = "${addon.key.value}/$position"

/**
 * The key of the row of the release playing, whatever its place in its add-on's answer: its row stays the same row when
 * the add-ons are asked again.
 */
public const val PLAYING_KEY: String = "playing"

/**
 * What a list of sources says of its releases besides what they are.
 *
 * @property pick the row key of the release Play picks, which stands in its place in a card.
 * @property playing the row key of the release playing, which stands first, in a card, and nowhere else.
 * @property speedBps the connection's usual speed, null while it is unknown.
 * @property clipOf the clip a release opened in place of the video; null for one that isn't known to.
 */
public class SourceMarks(
    public val pick: String? = null,
    public val playing: String? = null,
    public val speedBps: Long? = null,
    public val clipOf: (Release) -> SourceClip? = { null },
)

/**
 * The list of sources: [answers] is what the add-ons have said so far (null until the first answers) and [releases] the
 * playable ones among it, best first, an order the list keeps. It shows [filter]'s rows, and of each what [marks] says;
 * a filter whose resolution is no longer offered shows every release instead. Traced as `sources.content` with the
 * number of releases, on the thread that makes it.
 */
public fun sourcesContentOf(
    answers: AddonResponses<*>?,
    releases: List<Release>,
    filter: SourceFilter,
    marks: SourceMarks,
): SourcesContent =
    traced({ "sources.content n=${releases.size}" }) {
        val answered = answers?.answered ?: return SourcesContent.Searching
        val notices =
            answered
                .filter { it.outcome is Outcome.Failure }
                .map { "No answer from ${it.addon.manifest.name}" }
                .toImmutableList()
        when {
            releases.isNotEmpty() -> found(releases, filter, marks, notices, isSearching = !answers.isComplete)
            !answers.isComplete -> SourcesContent.Searching
            answered.isNotEmpty() && notices.size == answered.size -> SourcesContent.Failed(notices)
            else -> SourcesContent.NoneFound(notices)
        }
    }

private fun found(
    releases: List<Release>,
    filter: SourceFilter,
    marks: SourceMarks,
    notices: ImmutableList<String>,
    isSearching: Boolean,
): SourcesContent.Found {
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
    // The release playing first, the others in the order they came.
    val (playing, others) =
        releases.filter { shown.admits(it) }.map { it to it.key }.partition { it.second == marks.playing }
    val rows = (playing + others).map { (release, key) -> rowOf(release, key, marks) }
    return SourcesContent.Found(
        found = releases.size,
        filters = filters.toImmutableList(),
        rows = rows.toImmutableList(),
        notices = notices,
        isSearching = isSearching,
    )
}

private const val ALL = "All"

private fun SourceFilter.admits(release: Release): Boolean =
    when (this) {
        SourceFilter.All -> true
        is SourceFilter.Only -> release.quality.resolution == resolution
    }

/** The row of [release], whose row [key] is worked out already. */
private fun rowOf(release: Release, key: String, marks: SourceMarks): SourceRowUi {
    val status = statusOf(release)
    val card = cardOf(key, marks)
    val service = release.availability.service?.takeIf { status == SourceStatus.Ready }?.let(::serviceName)
    val picked = card == SourceCard.PlayPicks
    return SourceRowUi(
        key = if (card == SourceCard.PlayingNow) PLAYING_KEY else key,
        badges = releaseBadges(release.quality),
        size = fileSizeOf(release.sizeBytes),
        name = release.name,
        status = status,
        via = service ?: release.addon.manifest.name,
        card = card,
        stall = stallOf(release.bitrateBps, marks.speedBps),
        clip = marks.clipOf(release),
        // The title page says these of what Play picks alone: one release's name read, not every row's.
        pickLine = if (picked) releaseLine(release.quality) else persistentListOf(),
        made = if (picked) releaseSourceOf(release.name)?.label else null,
    )
}

private fun statusOf(release: Release): SourceStatus =
    when (release.availability.cached) {
        true -> SourceStatus.Ready
        false -> SourceStatus.NotCached
        null -> SourceStatus.Unknown
    }

/** The card the row of [key] stands in: the one playing, Play's pick, or none. */
private fun cardOf(key: String, marks: SourceMarks): SourceCard? =
    when (key) {
        marks.playing -> SourceCard.PlayingNow
        marks.pick -> SourceCard.PlayPicks
        else -> null
    }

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

/** A debrid or Usenet service as it spells itself: "RealDebrid" for `realdebrid`. */
public fun serviceName(service: String): String =
    ServiceNames[service.lowercase(Locale.ROOT)] ?: service.replaceFirstChar { it.titlecase(Locale.ROOT) }
