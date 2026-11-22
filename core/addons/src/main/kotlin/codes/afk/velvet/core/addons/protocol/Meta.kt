package codes.afk.velvet.core.addons.protocol

import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.Cacheable
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.Video
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** The three `cache*` fields, in seconds, that add-ons may put beside their answer. */
@Serializable
internal data class CatalogResponseDto(
    val metas: List<MetaDto> = emptyList(),
    val cacheMaxAge: Long? = null,
    val staleRevalidate: Long? = null,
    val staleError: Long? = null,
)

@Serializable
internal data class MetaResponseDto(
    val meta: MetaDto? = null,
    val cacheMaxAge: Long? = null,
    val staleRevalidate: Long? = null,
    val staleError: Long? = null,
)

/** A title; catalogs list the preview fields and the meta call adds the rest. */
@Serializable
internal data class MetaDto(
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
    /** Add-ons send the rating as a string ("8.4") or a number, so it is read as either. */
    val imdbRating: JsonElement? = null,
    val genres: List<String> = emptyList(),
    /** The older spelling of [genres]. */
    val genre: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList(),
    val videos: List<VideoDto> = emptyList(),
)

@Serializable
internal data class VideoDto(
    val id: String,
    val title: String? = null,
    /** Cinemeta's name for [title]. */
    val name: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    /** Cinemeta's name for [episode]. */
    val number: Int? = null,
    val released: String? = null,
    val thumbnail: String? = null,
    val overview: String? = null,
    /** Cinemeta's name for [overview]. */
    val description: String? = null,
)

internal fun CatalogResponseDto.toModel(): Cacheable<List<MetaPreview>> =
    Cacheable(metas.map { it.toPreview() }, freshness(cacheMaxAge, staleRevalidate, staleError))

internal fun MetaResponseDto.toModel(): Cacheable<MetaDetail>? = meta?.let {
    Cacheable(it.toDetail(), freshness(cacheMaxAge, staleRevalidate, staleError))
}

/** Negative seconds are nonsense from a misbehaving add-on; they count as zero (always stale). */
private fun freshness(maxAge: Long?, staleRevalidate: Long?, staleError: Long?) =
    CacheFreshness(
        maxAge = seconds(maxAge),
        staleRevalidate = seconds(staleRevalidate),
        staleError = seconds(staleError),
    )

private fun seconds(value: Long?): Duration? = value?.coerceAtLeast(0)?.seconds

private fun MetaDto.toPreview() =
    MetaPreview(
        id = id,
        type = ContentType(type),
        name = name,
        poster = poster,
        releaseInfo = releaseInfo,
        imdbRating = rating(),
        genres = genres.ifEmpty { genre },
    )

private fun MetaDto.toDetail() =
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
        released = parseInstant(released),
        imdbRating = rating(),
        genres = genres.ifEmpty { genre },
        cast = cast,
        directors = director,
        videos = videos.map { it.toModel() },
    )

private fun VideoDto.toModel() =
    Video(
        id = id,
        title = title ?: name ?: id,
        season = season,
        episode = episode ?: number,
        released = parseInstant(released),
        thumbnail = thumbnail,
        overview = overview ?: description,
    )

private fun MetaDto.rating(): Double? = (imdbRating as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()

/** Release dates come from many add-ons; one that isn't ISO-8601 is treated as unknown rather than failing the page. */
private fun parseInstant(text: String?): Instant? =
    try {
        text?.let(Instant::parse)
    } catch (_: DateTimeParseException) {
        null
    }
