package codes.afk.velvet.core.database

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.Video
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

// The JSON that cached rows hold. These types are the stored format, separate from the model so that a change to the
// model is a compile error in the mappers here rather than a silent change of what is on disk. Every field has a
// default, so a row written by an older build still decodes.

private val json = Json { ignoreUnknownKeys = true }

@Serializable
internal data class PreviewPayload(
    val id: String,
    val type: String,
    val name: String,
    val poster: String? = null,
    val releaseInfo: String? = null,
    val imdbRating: Double? = null,
    val genres: List<String> = emptyList(),
    val background: String? = null,
    val logo: String? = null,
)

@Serializable
internal data class DetailPayload(
    val id: String,
    val type: String,
    val name: String,
    val poster: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val runtime: String? = null,
    val released: String? = null,
    val imdbRating: Double? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val directors: List<String> = emptyList(),
    val videos: List<VideoPayload> = emptyList(),
    val writers: List<String> = emptyList(),
    val trailerYoutubeId: String? = null,
)

@Serializable
internal data class VideoPayload(
    val id: String,
    val title: String,
    val season: Int? = null,
    val episode: Int? = null,
    val released: String? = null,
    val thumbnail: String? = null,
    val overview: String? = null,
)

/** Encodes [value] for a cache row. */
internal fun <T> encode(serializer: KSerializer<T>, value: T): String = json.encodeToString(serializer, value)

/** Decodes a cache row, or null when it can't be read: a cache that doesn't decode is simply a miss. */
internal fun <T> decodeOrNull(serializer: KSerializer<T>, text: String): T? =
    try {
        json.decodeFromString(serializer, text)
    } catch (_: SerializationException) {
        null
    }

internal fun previewsSerializer(): KSerializer<List<PreviewPayload>> = ListSerializer(PreviewPayload.serializer())

internal fun MetaPreview.toPayload() =
    PreviewPayload(id, type.value, name, poster, releaseInfo, imdbRating, genres, background, logo)

internal fun PreviewPayload.toModel() =
    MetaPreview(id, ContentType(type), name, poster, releaseInfo, imdbRating, genres, background, logo)

internal fun MetaDetail.toPayload() =
    DetailPayload(
        id = id,
        type = type.value,
        name = name,
        poster = poster,
        background = background,
        logo = logo,
        description = description,
        releaseInfo = releaseInfo,
        runtime = runtime,
        released = released?.toString(),
        imdbRating = imdbRating,
        genres = genres,
        cast = cast,
        directors = directors,
        videos =
            videos.map {
                VideoPayload(it.id, it.title, it.season, it.episode, it.released?.toString(), it.thumbnail, it.overview)
            },
        writers = writers,
        trailerYoutubeId = trailerYoutubeId,
    )

internal fun DetailPayload.toModel() =
    MetaDetail(
        id = id,
        type = ContentType(type),
        name = name,
        poster = poster,
        background = background,
        logo = logo,
        description = description,
        releaseInfo = releaseInfo,
        runtime = runtime,
        released = released.toInstant(),
        imdbRating = imdbRating,
        genres = genres,
        cast = cast,
        directors = directors,
        videos =
            videos.map {
                Video(it.id, it.title, it.season, it.episode, it.released.toInstant(), it.thumbnail, it.overview)
            },
        writers = writers,
        trailerYoutubeId = trailerYoutubeId,
    )

private fun String?.toInstant(): Instant? =
    try {
        this?.let(Instant::parse)
    } catch (_: DateTimeParseException) {
        null
    }
