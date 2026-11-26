package codes.afk.velvet.core.model

/** One way to watch a title, as an add-on offers it. */
public data class Stream(
    val source: StreamSource,
    val name: String?,
    val description: String?,
    val subtitles: List<Subtitle>,
    val hints: StreamHints,
)

/**
 * ClearKey DRM credentials from the add-on's `behaviorHints.clearKey`. Both values are hex-encoded. They are secrets:
 * [toString] redacts them.
 */
public data class ClearKeyInfo(val keyId: String, val key: String) {
    override fun toString(): String = "ClearKeyInfo(redacted)"
}

/**
 * Where a stream's bytes come from; the protocol allows exactly one. Locations print nothing, because playable URLs
 * often embed debrid tokens and a host can identify the owner's network.
 */
public sealed interface StreamSource {
    /** A direct HTTP(S) link the player can open. */
    public data class Url(val url: String) : StreamSource {
        override fun toString(): String = "StreamSource.Url(redacted)"
    }

    /**
     * A raw torrent; [sources] are the tracker and DHT entries the add-on listed. Velvet shows these only from
     * AIOStreams.
     */
    public data class Torrent(val infoHash: String, val fileIndex: Int?, val sources: List<String>) : StreamSource

    /** A YouTube video id. */
    public data class YouTube(val id: String) : StreamSource

    /** A page to open outside the app. */
    public data class External(val url: String) : StreamSource {
        override fun toString(): String = "StreamSource.External(redacted)"
    }
}

/** The stream's `behaviorHints` that matter to the app. Header values can be credentials, so [toString] omits them. */
public data class StreamHints(
    val bingeGroup: String?,
    val filename: String?,
    val videoSize: Long?,
    val videoHash: String?,
    val requestHeaders: Map<String, String>,
    val responseHeaders: Map<String, String>,
    val countryWhitelist: List<String>,
    val clearKey: ClearKeyInfo? = null,
) {
    override fun toString(): String =
        "StreamHints(bingeGroup=$bingeGroup, filename=$filename, videoSize=$videoSize, videoHash=$videoHash, " +
            "requestHeaders=${requestHeaders.keys}, responseHeaders=${responseHeaders.keys}, " +
            "countryWhitelist=$countryWhitelist, clearKey=${clearKey != null})"
}
