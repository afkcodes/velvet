package codes.afk.velvet.core.addons.protocol

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.EpisodeRef
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaSummary
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.model.seasonCountOf
import codes.afk.velvet.core.network.velvetJson
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement

// A kept meta (MetaKept.kt) is read in two depths. A card or a hero reads it without its episodes: they are stepped
// over with JsonSpans, counted for the seasons and searched for the one video asked about, and the rest is decoded. A
// title's page decodes all of it.

internal const val VIDEOS = "videos"
internal const val SEASON = "season"
internal const val EPISODE = "episode"
internal const val NUMBER = "number"

/** What a card or a hero reads of a title: [MetaDto] without the people and the episodes. */
@Serializable
internal data class MetaSummaryDto(
    val id: String,
    val type: String,
    val name: String,
    val poster: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val runtime: String? = null,
    /** Add-ons send the rating as a string ("8.4") or a number, so it is read as either. */
    val imdbRating: JsonElement? = null,
    val genres: List<String> = emptyList(),
    /** The older spelling of [genres]. */
    val genre: List<String> = emptyList(),
)

/** What a card or a hero shows of the meta [text], with its video [videoId] when asked; null when it can't be read. */
internal fun readSummary(text: String, videoId: String?): MetaSummary? {
    val start = JsonSpans.skipSpace(text, 0)
    if (text.getOrNull(start) != '{') return null
    val videos = JsonSpans.member(text, start, VIDEOS)?.takeIf { text[it.first] == '[' }
    return decodeOrNull(MetaSummaryDto.serializer(), withoutEpisodes(text, videos))
        ?.toSummary(
            seasonCount = videos?.let { seasonCountIn(text, it) },
            video = if (videos == null || videoId == null) null else videoIn(text, videos, videoId),
        )
}

/** The whole detail in the meta [text], episodes and all; null when it can't be read. */
internal fun readDetail(text: String): MetaDetail? = decodeOrNull(MetaDto.serializer(), text)?.toDetail()

/** [text] with its [videos] emptied, so decoding it never reads the episodes into strings and objects. */
private fun withoutEpisodes(text: String, videos: IntRange?): String =
    if (videos == null) text
    else
        buildString(text.length - (videos.last - videos.first)) {
            append(text, 0, videos.first).append("[]").append(text, videos.last + 1, text.length)
        }

private fun <T> decodeOrNull(strategy: DeserializationStrategy<T>, text: String): T? =
    try {
        velvetJson.decodeFromString(strategy, text)
    } catch (_: SerializationException) {
        null
    }

private fun MetaSummaryDto.toSummary(seasonCount: Int?, video: Video?) =
    MetaSummary(
        id = id,
        type = ContentType(type),
        name = name,
        poster = poster,
        background = background,
        logo = logo,
        description = description,
        releaseInfo = releaseInfo,
        runtime = runtime,
        imdbRating = ratingOf(imdbRating),
        genres = genres.ifEmpty { genre },
        seasonCount = seasonCount,
        video = video,
    )

/** The seasons of the episodes in [videos], counted as [seasonCountOf] counts them. */
private fun seasonCountIn(json: String, videos: IntRange): Int? {
    val seasons = HashSet<Int>()
    JsonSpans.forEachElement(json, videos.first) { start, _ ->
        intMember(json, start, SEASON)?.let(seasons::add)
        true
    }
    return seasonCountOf(seasons)
}

/**
 * The video [videoId] among [videos], as [codes.afk.velvet.core.model.videoFor] finds it: by its id, else its place.
 */
private fun videoIn(json: String, videos: IntRange, videoId: String): Video? {
    val place = EpisodeRef.of(videoId)
    var byId: IntRange? = null
    var byPlace: IntRange? = null
    JsonSpans.forEachElement(json, videos.first) { start, end ->
        val id = if (json[start] == '{') JsonSpans.member(json, start, "id") else null
        when {
            id != null && isJsonString(json, id, videoId) -> byId = start until end
            byPlace == null && place != null && isAt(json, start, place) -> byPlace = start until end
        }
        byId == null
    }
    return (byId ?: byPlace)?.let { decodeOrNull(VideoDto.serializer(), json.substring(it))?.toModel() }
}

/** Whether the episode object at [start] is the one at [place]: its season, and its number (`episode`, or `number`). */
private fun isAt(json: String, start: Int, place: EpisodeRef): Boolean =
    intMember(json, start, SEASON) == place.season &&
        (intMember(json, start, EPISODE) ?: intMember(json, start, NUMBER)) == place.number

/** The whole number member [key] of the object at [start] holds; null when it is not one, or not an object. */
private fun intMember(json: String, start: Int, key: String): Int? =
    if (json[start] != '{') null else JsonSpans.member(json, start, key)?.let { jsonIntAt(json, it) }
