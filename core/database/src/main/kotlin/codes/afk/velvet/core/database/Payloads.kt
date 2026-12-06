package codes.afk.velvet.core.database

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

// The JSON that cached rows hold. These types are the stored format, separate from the model so that a change to the
// model is a compile error in the mappers here rather than a silent change of what is on disk. Every field has a
// default, so a row written by an older build still decodes. A title's detail is the exception: it is kept as its
// add-on wrote it (MetaStore).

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
