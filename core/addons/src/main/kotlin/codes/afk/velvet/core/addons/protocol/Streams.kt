package codes.afk.velvet.core.addons.protocol

import codes.afk.velvet.core.model.ClearKeyInfo
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.Subtitle
import java.util.Locale
import kotlinx.serialization.Serializable

@Serializable internal data class StreamsResponseDto(val streams: List<StreamDto> = emptyList())

@Serializable internal data class SubtitlesResponseDto(val subtitles: List<SubtitleDto> = emptyList())

/** A stream; the protocol allows exactly one of [url], [infoHash], [ytId] and [externalUrl]. */
@Serializable
internal data class StreamDto(
    val url: String? = null,
    val infoHash: String? = null,
    val fileIdx: Int? = null,
    val sources: List<String>? = null,
    val ytId: String? = null,
    val externalUrl: String? = null,
    val name: String? = null,
    /** The older field for what is now [description]. */
    val title: String? = null,
    val description: String? = null,
    val subtitles: List<SubtitleDto> = emptyList(),
    val behaviorHints: StreamHintsDto? = null,
)

@Serializable
internal data class StreamHintsDto(
    val bingeGroup: String? = null,
    val filename: String? = null,
    val videoSize: Long? = null,
    val videoHash: String? = null,
    val proxyHeaders: ProxyHeadersDto? = null,
    val countryWhitelist: List<String> = emptyList(),
    val clearKey: ClearKeyDto? = null,
)

@Serializable internal data class ClearKeyDto(val keyId: String? = null, val key: String? = null)

@Serializable
internal data class ProxyHeadersDto(
    val request: Map<String, String> = emptyMap(),
    val response: Map<String, String> = emptyMap(),
)

@Serializable internal data class SubtitleDto(val id: String? = null, val url: String? = null, val lang: String? = null)

/** Entries without a usable source are dropped: there is nothing to play or open. */
internal fun StreamsResponseDto.toModel(): List<Stream> = streams.mapNotNull { it.toModel() }

internal fun SubtitlesResponseDto.toModel(): List<Subtitle> = subtitles.mapNotNull { it.toModel() }

private fun StreamDto.toModel(): Stream? {
    val source = streamSource(url, infoHash, fileIdx, sources, ytId, externalUrl) ?: return null
    return Stream(
        source = source,
        name = name,
        description = description ?: title,
        subtitles = subtitles.mapNotNull { it.toModel() },
        hints =
            StreamHints(
                bingeGroup = behaviorHints?.bingeGroup,
                filename = behaviorHints?.filename,
                videoSize = behaviorHints?.videoSize,
                videoHash = behaviorHints?.videoHash,
                requestHeaders = behaviorHints?.proxyHeaders?.request.orEmpty(),
                responseHeaders = behaviorHints?.proxyHeaders?.response.orEmpty(),
                countryWhitelist = behaviorHints?.countryWhitelist.orEmpty(),
                clearKey = behaviorHints?.clearKey?.toClearKeyInfo(),
            ),
    )
}

private fun SubtitleDto.toModel(): Subtitle? = url?.let {
    Subtitle(id = id ?: it, url = it, language = lang ?: UNDETERMINED_LANGUAGE)
}

/** ISO 639-2 code for "language not given". */
private const val UNDETERMINED_LANGUAGE = "und"

/** A ClearKey key id or key: 16 bytes in 32 hex digits, as add-ons write them (a key id also as a UUID). */
private val ClearKeyHex = Regex("[0-9a-f]{32}")

/**
 * Both halves, or nothing: a key id or key that isn't 16 bytes of hex is dropped here, so the player never meets one it
 * can't make a license from.
 */
private fun ClearKeyDto.toClearKeyInfo(): ClearKeyInfo? {
    val id = keyId?.let(::clearKeyHex)
    val k = key?.let(::clearKeyHex)
    return if (id != null && k != null) ClearKeyInfo(keyId = id, key = k) else null
}

private fun clearKeyHex(value: String): String? =
    value.trim().replace("-", "").lowercase(Locale.ROOT).takeIf(ClearKeyHex::matches)

/**
 * The one source a stream or search result points at, checked in the order players prefer: a direct URL, then a
 * torrent, then YouTube, then a page to open elsewhere. Null when none of them is present.
 */
internal fun streamSource(
    url: String?,
    infoHash: String?,
    fileIdx: Int?,
    sources: List<String>?,
    ytId: String?,
    externalUrl: String?,
): StreamSource? =
    when {
        !url.isNullOrBlank() -> StreamSource.Url(url)
        !infoHash.isNullOrBlank() -> StreamSource.Torrent(infoHash, fileIdx, sources.orEmpty())
        !ytId.isNullOrBlank() -> StreamSource.YouTube(ytId)
        !externalUrl.isNullOrBlank() -> StreamSource.External(externalUrl)
        else -> null
    }
