package codes.afk.velvet.feature.home

import codes.afk.velvet.core.data.QualityRepository
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.ui.qualityBadges
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** The quality badges of a hero: what the video its Play button starts is offered in. */
internal class HeroBadges
@Inject
constructor(private val quality: QualityRepository, private val videos: VideoInfoLoader) {
    /** The badges of [hero] (see [qualityBadges]); empty when nothing is known about its video. */
    suspend fun of(hero: HeroUi): ImmutableList<String> {
        val videoId = videoOf(hero) ?: return persistentListOf()
        return qualityBadges(quality.quality(hero.type, videoId))
    }

    /** The video Play starts: the one being resumed, a movie itself, or a series' first episode. */
    private suspend fun videoOf(hero: HeroUi): String? =
        when {
            hero.resumeVideoId != null -> hero.resumeVideoId
            hero.type == ContentType.Series -> videos.defaultVideo(hero.type, hero.titleId)?.videoId
            else -> hero.titleId
        }
}
