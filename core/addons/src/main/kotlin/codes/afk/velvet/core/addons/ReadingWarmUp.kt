package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonBehaviorHints
import codes.afk.velvet.core.model.AddonManifest
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import kotlin.time.Duration.Companion.minutes

/**
 * Builds, ahead of a title's first read, all that reading streams builds once in a process ([ReadingParts]: its
 * patterns and tables), and has the platform load what it loads on a first search and a first ranking: its tables of
 * case and of characters, its names of languages, and what [device] decodes. It reads and ranks a few made-up streams
 * of every kind ranking meets (signs in names and in descriptions, every service's way of writing them, Dolby Vision
 * profiles, editions, languages by flag and by name, a title watched in Hindi on a measured connection), then builds
 * any part they didn't ask for. On a television the first read of a process paid seconds for this; afterwards opening a
 * title pays nothing of it. Traced as `streams.warmUp`. Main-unsafe: it works for as long as it takes, on the caller's
 * thread.
 */
public fun warmUpReading(device: PlaybackCapabilities) {
    traced("streams.warmUp") {
        val (answers, details) = warmUpAnswers()
        val reader = StreamReader()
        val ranked = rankReleases(answers, details, WarmUpViewing, device, reader)
        summarizeQuality(answers, details, captions = true, device, reader)
        ranked
            .firstNotNullOfOrNull { release -> release.bitrateBps?.let { PlayingRelease(release, it) } }
            ?.let {
                lighterRelease(it, answers, details, WarmUpViewing, device, reader = reader)
            }
        for (response in answers) {
            val known = if (response.addon.isAiostreams) details else emptyList()
            (response.outcome as Outcome.Success).value.forEach { stream ->
                reader.readingOf(stream, known).run {
                    spoken.lacks(WarmUpViewing.audioLanguages)
                    edition
                }
            }
        }
        ReadingParts.buildAll()
    }
}

/** A title watched in Hindi, 1080p preferred, on a connection measured at 25 Mb/s: what makes ranking read the most. */
private val WarmUpViewing =
    Viewing(PreferredQuality.FullHd, listOf("hin", "hi"), 25_000_000, 120.minutes, titleLanguage = "hin")

/** Made-up answers of two add-ons, one of them AIOStreams with a Search API detail; no link leads anywhere. */
private fun warmUpAnswers(): Pair<List<AddonResponse<List<Stream>>>, List<SearchResult>> {
    val plain = warmUpAddon("plain", isAiostreams = false)
    val aio = warmUpAddon("aiostreams", isAiostreams = true)
    val streams = WarmUpWords.mapIndexed { i, (name, description) -> warmUpStream(i, name, description) }
    val aioStream = warmUpStream(streams.size, "[TB⚡] AIOStreams 2160p", "Film.2024.2160p.WEB-DL.DV.H265-GRP")
    val detail =
        SearchResult(
            source = aioStream.source,
            filename = "Film.2024.2160p.WEB-DL.DV.HDR10.H265-GRP.mkv",
            bingeGroup = null,
            resolution = "2160p",
            quality = "WEB-DL",
            encode = "HEVC",
            visualTags = listOf("DV", "HDR10"),
            audioTags = listOf("Atmos"),
            releaseGroup = "GRP",
            sizeBytes = 21_400_000_000,
            bitrate = null,
            seeders = 40,
            service = "torbox",
            cached = true,
            indexer = "Indexer",
        )
    val answers =
        listOf(
            AddonResponse(aio, Outcome.Success(listOf(aioStream))),
            AddonResponse(plain, Outcome.Success(streams)),
        )
    return answers to listOf(detail)
}

/** The names and descriptions of the made-up streams: each add-on's way of writing what a release is. */
private val WarmUpWords =
    listOf(
        "[RD+] Torrentio\n4k DV | HDR" to
            "Film.2024.2160p.UHD.BluRay.REMUX.DV.HDR10.HEVC.TrueHD.Atmos.7.1-GRP\n👤 12 💾 58.4 GB ⚙️ Tracker\n" +
                "Multi Audio / 🇮🇳 / 🇬🇧",
        "[RD⚡] Comet 1080p" to "Film.2024.1080p.WEB-DL.DDP5 1.H.264-GRP\n💾 7.2 GB 🔎 Tracker\n🌎 Hindi/English",
        "⚡️ [RD]\nStremThru\n720p" to "📄 Film.2024.720p.HDTV.x265.AAC-GRP.mkv\n💾 900 MB 👤 3",
        "TorBox ⚡ Instant" to "Film 2024 Extended Director's Cut 1080p BluRay x264 6CH Dual Audio हिंदी IMAX",
        "[TB] Film 4K" to "⚡Ready (TB) Film.2024.4320p.8K.UHD.DoVi.P7.FEL.HDR10+.AV1.Opus Unrated 1.2 TiB",
        "MediaFusion 🧲 TRB ⏳ 1080P" to "Film 2024 1080p BluRay.Remux.DV.P8.AVC.DTS-HD.MA.5.1-GRP\n💾 31 GB",
        "Easynews+ ✨ 4K 🎫" to "Film (2024) 2160p WEB DV P5 HEVC EAC3 Hindi Tamil Telugu ITA ENG",
    )

private fun warmUpAddon(id: String, isAiostreams: Boolean): Addon =
    Addon(
        checkNotNull(AddonUrl.parse("https://$id.example.invalid/manifest.json")),
        AddonManifest(id, id, "1", null, null, emptyList(), emptyList(), emptyList(), AddonBehaviorHints(false, false)),
        isAiostreams,
    )

private fun warmUpStream(index: Int, name: String, description: String): Stream =
    Stream(
        source = StreamSource.Url("https://cdn.example.invalid/$index.mkv"),
        name = name,
        description = description,
        subtitles = emptyList(),
        hints =
            StreamHints(
                bingeGroup = null,
                filename = if (index % 2 == 0) "Film.2024.$index.mkv" else null,
                videoSize = null,
                videoHash = null,
                requestHeaders = emptyMap(),
                responseHeaders = emptyMap(),
                countryWhitelist = emptyList(),
            ),
    )
