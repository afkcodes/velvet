package codes.afk.velvet.feature.home

import codes.afk.velvet.core.data.QualityRepository
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

private const val CAPTIONS = "CC"

/** The quality badges of a hero: what the video its Play button starts is offered in. */
internal class HeroBadges
@Inject
constructor(private val quality: QualityRepository, private val videos: VideoInfoLoader) {
    /** The badges of [hero]; empty when nothing is known about its video. */
    suspend fun of(hero: HeroUi): ImmutableList<String> {
        val videoId = videoOf(hero) ?: return persistentListOf()
        return badgesOf(quality.quality(hero.type, videoId))
    }

    /** The video Play starts: the one being resumed, a movie itself, or a series' first episode. */
    private suspend fun videoOf(hero: HeroUi): String? =
        when {
            hero.resumeVideoId != null -> hero.resumeVideoId
            hero.type == ContentType.Series -> videos.defaultVideo(hero.type, hero.titleId)?.videoId
            else -> hero.titleId
        }
}

/**
 * The badges for [summary], in the hero's order: resolution (4K or 1080p; anything lower has none), dynamic range,
 * audio, then CC when there are subtitles. Empty when nothing is known.
 */
internal fun badgesOf(summary: QualitySummary?): ImmutableList<String> =
    if (summary == null) {
        persistentListOf()
    } else {
        listOfNotNull(
                summary.resolution?.label,
                summary.dynamicRange?.label,
                summary.audio?.label,
                CAPTIONS.takeIf { summary.captions },
            )
            .toImmutableList()
    }

private val Resolution.label: String?
    get() =
        when (this) {
            Resolution.Uhd -> "4K"
            Resolution.FullHd -> "1080p"
            Resolution.Hd,
            Resolution.Sd -> null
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
