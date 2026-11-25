package codes.afk.velvet.core.ui

import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

// The words quality badges say: one way for every screen (Home's hero, a title's page and its sources). The model holds
// facts; these are how Velvet writes them.

private const val CAPTIONS = "CC"

/**
 * The badges of a title, for what the video its Play button starts is offered in: resolution (8K, 4K or 1080p; anything
 * lower has none), dynamic range, audio, then CC when there are subtitles. Empty when nothing is known.
 */
public fun qualityBadges(summary: QualitySummary?): ImmutableList<String> =
    if (summary == null) {
        persistentListOf()
    } else {
        listOfNotNull(
                summary.resolution?.takeIf { it <= Resolution.FullHd }?.label,
                summary.dynamicRange?.label,
                summary.audio?.label,
                CAPTIONS.takeIf { summary.captions },
            )
            .toImmutableList()
    }

/**
 * The badges of one release in a list of sources: its resolution whatever it is (a list is chosen from, so 720p says
 * 720p), its dynamic range and its audio. Empty when the release names none of them.
 */
public fun releaseBadges(quality: QualitySummary): ImmutableList<String> =
    listOfNotNull(quality.resolution?.label, quality.dynamicRange?.label, quality.audio?.label).toImmutableList()

/** "8K", "4K", "1080p", "720p", "480p": how a resolution is written on a badge or a filter. */
public val Resolution.label: String
    get() =
        when (this) {
            Resolution.EightK -> "8K"
            Resolution.Uhd -> "4K"
            Resolution.FullHd -> "1080p"
            Resolution.Hd -> "720p"
            Resolution.Sd -> "480p"
        }

private val DynamicRange.label: String
    get() =
        when (this) {
            DynamicRange.DolbyVision -> "Dolby Vision"
            DynamicRange.Hdr10Plus -> "HDR10+"
            DynamicRange.Hdr10 -> "HDR10"
        }

private val AudioFormat.label: String
    get() =
        when (this) {
            AudioFormat.Atmos -> "Atmos"
            AudioFormat.Surround71 -> "7.1"
            AudioFormat.Surround51 -> "5.1"
        }
