package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Which episode a video is: [season] and [number] are read from the video's id, [title] from the add-on when it lists
 * it.
 */
public data class EpisodeInfo(val season: Int?, val number: Int?, val title: String?)

/**
 * What the stream list and the player say about a video: the title's name and poster, and the episode when it is one.
 */
public data class VideoInfo(
    /** A movie id, or an episode id such as `tt0903747:1:1`. */
    val videoId: String,
    /** The id of the movie or series, which an episode's video id starts with. */
    val titleId: String,
    val name: String,
    val poster: String?,
    val backdrop: String?,
    val episode: EpisodeInfo?,
    /** The title's logo (a picture of its name), for the player's start screen. */
    val logo: String? = null,
)

/**
 * Looks up what to call a video. Both the stream list and the player need it, and so does the app when Home asks to
 * play a title; it reads [MetaRepository], which is cached, so it is quick for any title the viewer has seen.
 */
public class VideoInfoLoader @Inject constructor(private val meta: MetaRepository) {
    /** [videoId] is a movie id, or an episode id such as `tt0903747:1:1`. Null when no add-on knows the title. */
    public suspend fun info(type: ContentType, videoId: String): VideoInfo? =
        detail(type, titleIdOf(videoId))?.let { infoOf(it, videoId) }

    /**
     * What plays when a title is chosen without an episode: a movie itself, a series' first episode (not a special).
     */
    public suspend fun defaultVideo(type: ContentType, titleId: String): VideoInfo? {
        val detail = detail(type, titleId) ?: return null
        val videoId = if (type == ContentType.Series) detail.firstEpisodeId() else titleId
        return videoId?.let { infoOf(detail, it) }
    }

    private fun MetaDetail.firstEpisodeId(): String? =
        videos
            .filter { (it.season ?: 0) > 0 }
            .minWithOrNull(compareBy({ it.season }, { it.episode ?: Int.MAX_VALUE }))
            ?.id

    private suspend fun detail(type: ContentType, titleId: String): MetaDetail? =
        (meta.meta(type, titleId).first() as? Outcome.Success)?.value

    private fun infoOf(detail: MetaDetail, videoId: String): VideoInfo {
        val episode =
            if (videoId == detail.id) null
            else {
                val parts = videoId.split(':')
                val listed = detail.videos.firstOrNull { it.id == videoId }
                EpisodeInfo(
                    season = listed?.season ?: parts.getOrNull(1)?.toIntOrNull(),
                    number = listed?.episode ?: parts.getOrNull(2)?.toIntOrNull(),
                    title = listed?.title,
                )
            }
        return VideoInfo(videoId, detail.id, detail.name, detail.poster, detail.background, episode, detail.logo)
    }
}

/** "S2 · E3 · Live Free and Die", or as much of that as is known; null when nothing is. */
public val EpisodeInfo.label: String?
    get() =
        listOfNotNull(season?.let { "S$it" }, number?.let { "E$it" }, title?.takeIf { it.isNotBlank() })
            .joinToString(" · ")
            .ifEmpty { null }

/** The title a video belongs to: the id of a movie is its own, an episode id starts with its series' id. */
public fun titleIdOf(videoId: String): String = videoId.substringBefore(':')
