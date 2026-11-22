package codes.afk.velvet.core.testing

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
): Stream =
    Stream(
        source = StreamSource.Url(url),
        name = name,
        description = null,
        subtitles = emptyList(),
        hints =
            StreamHints(
                bingeGroup = null,
                filename = null,
                videoSize = null,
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
