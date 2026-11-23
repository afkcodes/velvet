package codes.afk.velvet.core.testing

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.SearchDetails
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AiostreamsAccount
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.Subtitle

// Builders for what the stream picker and the player deal with. Like the others, all values are invented.

public fun stream(
    name: String = "Stream",
    url: String = "https://cdn.example.net/fake-token/video.mkv",
    countryWhitelist: List<String> = emptyList(),
    bingeGroup: String? = null,
    description: String? = null,
    filename: String? = null,
    videoSize: Long? = null,
): Stream =
    Stream(
        source = StreamSource.Url(url),
        name = name,
        description = description,
        subtitles = emptyList(),
        hints =
            StreamHints(
                bingeGroup = bingeGroup,
                filename = filename,
                videoSize = videoSize,
                videoHash = null,
                requestHeaders = emptyMap(),
                responseHeaders = emptyMap(),
                countryWhitelist = countryWhitelist,
            ),
    )

public fun subtitle(language: String = "eng", url: String = "https://subs.example.net/$language.srt"): Subtitle =
    Subtitle(id = "$language-$url", url = url, language = language)

public fun searchResult(filename: String = "Movie.2024.2160p.mkv"): SearchResult =
    SearchResult(
        source = null,
        filename = filename,
        bingeGroup = null,
        resolution = "2160p",
        quality = null,
        encode = null,
        visualTags = emptyList(),
        audioTags = emptyList(),
        releaseGroup = null,
        sizeBytes = null,
        bitrate = null,
        seeders = null,
        service = null,
        cached = null,
        indexer = null,
    )

public fun aiostreamsAccount(): AiostreamsAccount =
    AiostreamsAccount(serverUrl = "https://aio.example.net", uuid = "fake-uuid", password = "fake-password")

/** What the stream repository says once [addon] has answered with [streams] and nobody else is asked. */
public fun streamResults(addon: Addon, vararg streams: Stream): StreamResults =
    StreamResults(
        sources =
            AddonResponses(listOf(AddonResponse(addon, Outcome.Success(streams.toList()))), pending = emptyList()),
        details = SearchDetails.NotConfigured,
    )
