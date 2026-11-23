package codes.afk.velvet.core.model

import java.time.Instant

/**
 * A title as a catalog lists it: enough for its card. [background] is the wide picture and [logo] the title's logo when
 * the add-on lists them with the title (Cinemeta does): a card shows the backdrop its title page opens on, with the
 * logo on it.
 */
public data class MetaPreview(
    val id: String,
    val type: ContentType,
    val name: String,
    val poster: String?,
    val releaseInfo: String?,
    val imdbRating: Double?,
    val genres: List<String>,
    val background: String? = null,
    val logo: String? = null,
)

/** A title as the detail screen shows it, with its episodes when it is a series. */
public data class MetaDetail(
    val id: String,
    val type: ContentType,
    val name: String,
    val poster: String?,
    val background: String?,
    val logo: String?,
    val description: String?,
    val releaseInfo: String?,
    val runtime: String?,
    val released: Instant?,
    val imdbRating: Double?,
    val genres: List<String>,
    val cast: List<String>,
    val directors: List<String>,
    val videos: List<Video>,
    val writers: List<String> = emptyList(),
    /** The YouTube id of the title's trailer when the add-on lists one (checked to be a well-formed id). */
    val trailerYoutubeId: String? = null,
)

/** An episode of a series (or a playable entry of another type). Its [id] is what the stream request uses. */
public data class Video(
    val id: String,
    val title: String,
    val season: Int?,
    val episode: Int?,
    val released: Instant?,
    val thumbnail: String?,
    val overview: String?,
)

/** The card view of this title, for saving it to the library. */
public fun MetaDetail.toPreview(): MetaPreview =
    MetaPreview(
        id = id,
        type = type,
        name = name,
        poster = poster,
        releaseInfo = releaseInfo,
        imdbRating = imdbRating,
        genres = genres,
        background = background,
    )
