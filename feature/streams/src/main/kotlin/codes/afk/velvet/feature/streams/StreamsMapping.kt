package codes.afk.velvet.feature.streams

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.SearchDetails
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.key
import java.util.Locale
import kotlinx.collections.immutable.toImmutableList

private const val MAX_LINES = 3
private const val MAX_BADGES = 6
private const val BYTES_PER_GB = 1_000_000_000L
private const val BYTES_PER_MB = 1_000_000L

/** What the list shows and which stream each row stands for. The streams never leave the ViewModel. */
internal data class StreamsView(val content: StreamsContent, val playable: Map<String, Stream>)

/**
 * The list from what has arrived. Nothing answered yet is [StreamsContent.Loading]. An add-on's releases are a section
 * as soon as it answers; one that failed is a notice, not a hole. Only links the player can open are listed: raw
 * torrents and links to other apps arrive with the full picker (phase 3).
 */
internal fun streamsView(results: StreamResults?, quality: PreferredQuality = PreferredQuality.Best): StreamsView {
    val sources = results?.sources
    val playable = mutableMapOf<String, Stream>()
    val sections = sources?.answered?.mapNotNull { sectionOf(it, results.details, quality, playable) }.orEmpty()
    val notices =
        sources
            ?.answered
            ?.filter { it.outcome is Outcome.Failure }
            ?.map { "No answer from ${it.addon.manifest.name}" }
            .orEmpty()
    val content =
        when {
            sources == null -> StreamsContent.Loading
            sections.isNotEmpty() ->
                StreamsContent.Loaded(sections.toImmutableList(), notices.toImmutableList(), !sources.isComplete)
            !sources.isComplete -> StreamsContent.Loading
            sources.answered.isNotEmpty() && notices.size == sources.answered.size ->
                StreamsContent.Failed(notices.toImmutableList())
            else -> StreamsContent.Empty(notices.toImmutableList())
        }
    return StreamsView(content, playable)
}

private fun sectionOf(
    response: AddonResponse<List<Stream>>,
    details: SearchDetails,
    quality: PreferredQuality,
    playable: MutableMap<String, Stream>,
): StreamSection? {
    val key = response.addon.key
    val known = (details as? SearchDetails.Loaded)?.results.takeIf { response.addon.isAiostreams }.orEmpty()
    val streams =
        (response.outcome as? Outcome.Success)
            ?.value
            .orEmpty()
            .filter { it.source is StreamSource.Url }
            .preferring(quality) { known.detailsOf(it)?.resolution }
    if (streams.isEmpty()) return null
    val rows = streams.mapIndexed { index, stream ->
        val rowKey = rowKey(key, index)
        playable[rowKey] = stream
        rowOf(rowKey, stream, known.detailsOf(stream))
    }
    return StreamSection(key.value, response.addon.manifest.name, rows.toImmutableList())
}

private fun rowKey(addon: AddonKey, index: Int) = "${addon.value}/$index"

private fun List<SearchResult>.detailsOf(stream: Stream): SearchResult? =
    firstOrNull { it.source != null && it.source == stream.source }
        ?: stream.hints.filename?.let { name -> firstOrNull { it.filename == name } }

private fun rowOf(key: String, stream: Stream, detail: SearchResult?): StreamRowUi {
    val title = stream.name.trimmedLines().firstOrNull { it.isNotBlank() } ?: stream.hints.filename ?: "Stream"
    return StreamRowUi(
        key = key,
        title = title,
        lines = linesOf(stream, title).toImmutableList(),
        badges = detail?.badges().orEmpty().toImmutableList(),
        size = sizeOf(detail?.sizeBytes ?: stream.hints.videoSize),
        status = detail?.cached?.let { if (it) ReleaseStatus.Ready else ReleaseStatus.NotCached },
        source = detail?.sourceLine(),
    )
}

private fun String?.trimmedLines(): List<String> = this?.lines().orEmpty().map { it.trim() }

private fun linesOf(stream: Stream, title: String): List<String> {
    val described = stream.description.trimmedLines().filter { it.isNotEmpty() }
    return described.ifEmpty { listOfNotNull(stream.hints.filename?.takeIf { it != title }) }.take(MAX_LINES)
}

private fun SearchResult.badges(): List<String> =
    (listOfNotNull(resolution) + visualTags + audioTags + listOfNotNull(encode)).distinct().take(MAX_BADGES)

private fun SearchResult.sourceLine(): String? =
    listOfNotNull(service?.replaceFirstChar { it.titlecase(Locale.ROOT) }, indexer, releaseGroup)
        .joinToString(" · ")
        .ifEmpty { null }

/** "78.4 GB" from one gigabyte up, "372 MB" below; null when the size is unknown. */
internal fun sizeOf(bytes: Long?): SizeUi? =
    when {
        bytes == null || bytes <= 0 -> null
        bytes >= BYTES_PER_GB -> SizeUi(String.format(Locale.ROOT, "%.1f", bytes.toDouble() / BYTES_PER_GB), "GB")
        else -> SizeUi((bytes / BYTES_PER_MB).toString(), "MB")
    }
