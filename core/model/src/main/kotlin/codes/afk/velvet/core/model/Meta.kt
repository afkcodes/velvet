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

/**
 * What a card or a hero shows of a title: its detail without the people and the list of episodes, which only its page
 * reads. A series' episodes are the bulk of its detail (hundreds of them, with their plots), so a summary is read
 * without them: [seasonCount] is counted and [video], the one asked about (an episode being watched), picked out.
 */
public data class MetaSummary(
    val id: String,
    val type: ContentType,
    val name: String,
    val poster: String?,
    val background: String?,
    val logo: String?,
    val description: String?,
    val releaseInfo: String?,
    val runtime: String?,
    val imdbRating: Double?,
    val genres: List<String>,
    /** How many numbered seasons the title lists ([seasonCountOf]); null when it lists none. */
    val seasonCount: Int?,
    /** The video that was asked about with the title, when it lists it; null otherwise. */
    val video: Video? = null,
)

/**
 * How many seasons these episodes' [seasons] make: the numbered ones, each once (specials, season 0, are not a season);
 * null when there are none.
 */
public fun seasonCountOf(seasons: Iterable<Int?>): Int? =
    seasons.filterNotNull().filter { it > 0 }.distinct().size.takeIf { it > 0 }

/**
 * The video [videoId] among these: the one with that id, else the episode its id names ([EpisodeRef]) by its season and
 * number, as an add-on whose ids are spelled otherwise lists it; null when there is neither.
 */
public fun List<Video>.videoFor(videoId: String): Video? =
    firstOrNull { it.id == videoId }
        ?: EpisodeRef.of(videoId)?.let { place ->
            firstOrNull { it.season == place.season && it.episode == place.number }
        }

/** What a card or a hero shows of this title, with its video [videoId] when it lists it (see [MetaSummary]). */
public fun MetaDetail.toSummary(videoId: String? = null): MetaSummary =
    MetaSummary(
        id = id,
        type = type,
        name = name,
        poster = poster,
        background = background,
        logo = logo,
        description = description,
        releaseInfo = releaseInfo,
        runtime = runtime,
        imdbRating = imdbRating,
        genres = genres,
        seasonCount = seasonCountOf(videos.map { it.season }),
        video = videoId?.let(videos::videoFor),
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
