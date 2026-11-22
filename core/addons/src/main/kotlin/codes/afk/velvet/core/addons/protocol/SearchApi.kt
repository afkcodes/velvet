package codes.afk.velvet.core.addons.protocol

import codes.afk.velvet.core.model.SearchResult
import kotlinx.serialization.Serializable

/**
 * The envelope of AIOStreams' `GET /api/v1/search` response (`success`, `data.results[]`). The fields are the ones
 * Velvet reads; the server sends many more, which are ignored.
 */
@Serializable internal data class SearchResponseDto(val success: Boolean = false, val data: SearchDataDto? = null)

@Serializable internal data class SearchDataDto(val results: List<SearchResultDto> = emptyList())

@Serializable
internal data class SearchResultDto(
    val url: String? = null,
    val infoHash: String? = null,
    val fileIdx: Int? = null,
    val sources: List<String>? = null,
    val ytId: String? = null,
    val externalUrl: String? = null,
    val filename: String? = null,
    val bingeGroup: String? = null,
    /** JavaScript numbers: whole in practice, but read as doubles so a fractional value can't fail the response. */
    val size: Double? = null,
    val bitrate: Double? = null,
    val seeders: Int? = null,
    val indexer: String? = null,
    val service: String? = null,
    val cached: Boolean? = null,
    val parsedFile: ParsedFileDto? = null,
)

/** What AIOStreams parsed out of the release's file name. */
@Serializable
internal data class ParsedFileDto(
    val resolution: String? = null,
    val quality: String? = null,
    val encode: String? = null,
    val releaseGroup: String? = null,
    val visualTags: List<String> = emptyList(),
    val audioTags: List<String> = emptyList(),
)

internal fun SearchResultDto.toModel() =
    SearchResult(
        source = streamSource(url, infoHash, fileIdx, sources, ytId, externalUrl),
        filename = filename,
        bingeGroup = bingeGroup,
        resolution = parsedFile?.resolution,
        quality = parsedFile?.quality,
        encode = parsedFile?.encode,
        visualTags = parsedFile?.visualTags.orEmpty(),
        audioTags = parsedFile?.audioTags.orEmpty(),
        releaseGroup = parsedFile?.releaseGroup,
        sizeBytes = size?.toLong(),
        bitrate = bitrate?.toLong(),
        seeders = seeders,
        service = service,
        cached = cached,
        indexer = indexer,
    )
