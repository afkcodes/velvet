package codes.afk.velvet.core.model

/**
 * The structured details AIOStreams' Search API reports for one release, so the app doesn't have to guess them from the
 * stream's text. Every field the server may leave out is nullable or an empty list.
 */
public data class SearchResult(
    val source: StreamSource?,
    val filename: String?,
    val bingeGroup: String?,
    val resolution: String?,
    val quality: String?,
    val encode: String?,
    val visualTags: List<String>,
    val audioTags: List<String>,
    val releaseGroup: String?,
    val sizeBytes: Long?,
    val bitrate: Long?,
    val seeders: Int?,
    val service: String?,
    val cached: Boolean?,
    val indexer: String?,
)
