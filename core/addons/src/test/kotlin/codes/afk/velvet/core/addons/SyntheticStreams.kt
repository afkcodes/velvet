package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import java.util.Locale
import kotlin.random.Random

// Made-up stream lists shaped like the debrid add-ons' answers (Torrentio, Comet, StremThru and AIOStreams): multi-line
// names with emoji, scene release names, sizes, seeders, debrid tags and behaviorHints. Nothing here comes from a real
// answer: every link is example.net and every hash is made from a counter.

private val Heights = listOf("2160p" to 30, "1080p" to 45, "720p" to 15, "480p" to 4, "" to 6)
private val Sources =
    listOf("UHD.BluRay.REMUX", "BluRay.REMUX", "BluRay", "WEB-DL", "WEBRip", "HDTV", "BDRip", "UHD.BluRay")
private val Ranges = listOf("DV.HDR10", "DV", "DoVi.P7", "HDR10+", "HDR", "", "", "")
private val Codecs = listOf("HEVC", "x265", "H.264", "x264", "AV1", "AVC", "H265")
private val Sounds =
    listOf("TrueHD.Atmos.7.1", "DDP5.1.Atmos", "DTS-HD.MA.7.1", "DD+5.1", "AAC2.0", "EAC3.5.1", "FLAC.2.0", "DTS.5.1")
private val Languages = listOf("", "", "", "MULTi", "ITA.ENG", "Hindi", "FRENCH", "GER", "Dual.Audio", "ENG")
private val Editions = listOf("", "", "", "", "IMAX", "Extended", "Directors.Cut", "Unrated")
private val Groups = listOf("FGT", "FLUX", "NTb", "CMRG", "YIFY", "RARBG", "TEPES", "SPHD", "playWEB", "BHDStudio")
private val Trackers = listOf("ThePirateBay", "1337x", "YTS", "RARBG", "TorrentGalaxy", "Knaben", "Zilean")
private val Flags = listOf("🇬🇧", "🇮🇹", "🇫🇷", "🇪🇸", "🇩🇪", "🇮🇳", "🇯🇵", "🇷🇺")
private val Services = listOf("RD", "TB", "AD", "PM")
private const val TORRENT_EVERY = 30
private val ServiceIds = mapOf("RD" to "realdebrid", "TB" to "torbox", "AD" to "alldebrid", "PM" to "premiumize")

/** One made-up release: what add-ons build their stream text from. */
private class Made(
    val name: String,
    val height: String,
    val ranges: String,
    val sizeBytes: Long,
    val seeders: Int,
    val tracker: String,
    val ready: Boolean?,
    val service: String,
    val flags: List<String>,
)

/** Made-up releases of one film, deterministic for a [seed]. */
class SyntheticStreams(seed: Int) {
    private val random = Random(seed)
    private var counter = 0

    private fun <T> pick(items: List<T>): T = items[random.nextInt(items.size)]

    private fun weighted(items: List<Pair<String, Int>>): String {
        var roll = random.nextInt(items.sumOf { it.second })
        return items.first { (_, weight) -> (roll - weight).also { roll = it } < 0 }.first
    }

    private fun made(): Made {
        val height = weighted(Heights)
        val source = pick(Sources)
        val ranges = if (height == "2160p") pick(Ranges) else pick(Ranges.takeLast(4))
        val parts =
            listOf("Dune.Part.Two.2024", pick(Editions), height, source, ranges, pick(Codecs), pick(Sounds)).filter {
                it.isNotEmpty()
            } + pick(Languages).takeIf { it.isNotEmpty() }
        val name = parts.filterNotNull().joinToString(".") + "-" + pick(Groups)
        return Made(
            name = name,
            height = height,
            ranges = ranges,
            sizeBytes = sizeFor(height, source),
            seeders = random.nextInt(2_000),
            tracker = pick(Trackers),
            ready =
                when (random.nextInt(10)) {
                    in 0..5 -> true
                    in 6..8 -> false
                    else -> null
                },
            service = pick(Services),
            flags = List(random.nextInt(3)) { pick(Flags) }.distinct(),
        )
    }

    private fun sizeFor(height: String, source: String): Long {
        val gigabytes =
            when {
                random.nextInt(40) == 0 -> random.nextDouble(0.005, 0.05) // a sample or a fake
                height == "2160p" && "REMUX" in source -> random.nextDouble(45.0, 95.0)
                height == "2160p" -> random.nextDouble(8.0, 30.0)
                height == "1080p" -> random.nextDouble(1.5, 25.0)
                else -> random.nextDouble(0.4, 4.0)
            }
        return (gigabytes * 1e9).toLong()
    }

    private fun link(): StreamSource.Url = StreamSource.Url("https://cdn.example.net/play/${++counter}/video.mkv")

    /** Now and then a torrent, which the player can't open: it keeps its place in the answer but is no release. */
    private fun linkOrTorrent(): StreamSource =
        if (random.nextInt(TORRENT_EVERY) == 0) StreamSource.Torrent("%040x".format(++counter), 0, emptyList())
        else link()

    private fun size(bytes: Long): String =
        if (bytes >= 1e9) String.format(Locale.ROOT, "%.1f GB", bytes / 1e9)
        else String.format(Locale.ROOT, "%.0f MB", bytes / 1e6)

    private fun hints(made: Made, group: String, size: Boolean = true) =
        StreamHints(
            bingeGroup = group,
            filename = "${made.name}.mkv",
            videoSize = made.sizeBytes.takeIf { size },
            videoHash = null,
            requestHeaders = emptyMap(),
            responseHeaders = emptyMap(),
            countryWhitelist = emptyList(),
        )

    private fun label(height: String): String =
        when (height) {
            "2160p" -> "4k"
            "" -> "Unknown"
            else -> height
        }

    /** Torrentio with a debrid service: "[RD+] Torrentio\n4k DV | HDR", the release and its file, then 👤 💾 ⚙️. */
    fun torrentio(count: Int): List<Stream> =
        List(count) {
            val made = made()
            val tag =
                when (made.ready) {
                    true -> "[${made.service}+]"
                    else -> "[${made.service} download]"
                }
            val ranges = made.ranges.replace(".", " | ").takeIf { it.isNotEmpty() }?.let { " $it" }.orEmpty()
            val flags = made.flags.takeIf { it.isNotEmpty() }?.joinToString(" / ", prefix = "\n").orEmpty()
            Stream(
                source = link(),
                name = "$tag Torrentio\n${label(made.height)}$ranges",
                description =
                    "${made.name.replace('.', ' ')}\n${made.name}.mkv\n👤 ${made.seeders} 💾 ${size(made.sizeBytes)} " +
                        "⚙️ ${made.tracker}$flags",
                subtitles = emptyList(),
                hints = hints(made, "torrentio|${label(made.height)}|${made.ranges}", size = false),
            )
        }

    /** Comet: "[RD⚡] Comet 2160p", the release, 💿 🎞️ 🎧, then 💾 🔎 and 🌎 languages. */
    fun comet(count: Int): List<Stream> =
        List(count) {
            val made = made()
            val sign =
                when (made.ready) {
                    true -> "⚡"
                    false -> "⬇️"
                    null -> ""
                }
            Stream(
                source = link(),
                name = "[${made.service}$sign] Comet ${made.height.ifEmpty { "Unknown" }}",
                description =
                    "${made.name}\n💿 ${made.ranges.replace(".", " | ")} 🎧 ${made.name.substringAfterLast('-')}\n" +
                        "💾 ${size(made.sizeBytes)} 🔎 ${made.tracker}\n🌎 ${made.flags.joinToString("/")}",
                subtitles = emptyList(),
                hints = hints(made, "comet|${made.service.lowercase()}|${counter.toString(16).padStart(8, '0')}"),
            )
        }

    /** StremThru Torz: "⚡️ [RD]\nStremThru\n2160p" when ready, the bare tag when not; the release, 💾 and 👤. */
    fun stremThru(count: Int): List<Stream> =
        List(count) {
            val made = made()
            val tag = if (made.ready == true) "⚡️ [${made.service}]" else "[${made.service}]"
            Stream(
                source = linkOrTorrent(),
                name = "$tag\nStremThru\n${made.height.ifEmpty { "Unknown" }}",
                description = "📄 ${made.name}.mkv\n💾 ${size(made.sizeBytes)}  👤 ${made.seeders}\n⚙️ ${made.tracker}",
                subtitles = emptyList(),
                hints = hints(made, "stremthru|${counter.toString(16)}"),
            )
        }

    /** AIOStreams in its default layout, with the Search API's details of every other release. */
    fun aiostreams(count: Int): Pair<List<Stream>, List<SearchResult>> {
        val streams = mutableListOf<Stream>()
        val details = mutableListOf<SearchResult>()
        repeat(count) {
            val made = made()
            val sign =
                when (made.ready) {
                    true -> "⚡"
                    false -> "⏳"
                    null -> ""
                }
            val stream =
                Stream(
                    source = link(),
                    name = "[${made.service}$sign] AIOStreams ${made.height.ifEmpty { "Unknown" }}",
                    description = "${made.name}\n📦 ${size(made.sizeBytes)} 👤 ${made.seeders}\n🔍 ${made.tracker}",
                    subtitles = emptyList(),
                    hints = hints(made, "aiostreams|${counter.toString(16)}"),
                )
            streams += stream
            if (it % 2 == 0) details += detailOf(made, stream)
        }
        return streams to details
    }

    private fun detailOf(made: Made, stream: Stream) =
        SearchResult(
            source = stream.source,
            filename = "${made.name}.mkv",
            bingeGroup = stream.hints.bingeGroup,
            resolution = made.height.ifEmpty { null },
            quality = made.name.split('.').firstOrNull { "BluRay" in it || "WEB" in it },
            encode = made.name.split('.').firstOrNull { it in Codecs },
            visualTags = made.ranges.split('.').filter { it.isNotEmpty() },
            audioTags = if (made.seeders % 3 == 0) listOf("Atmos", "TrueHD") else emptyList(),
            releaseGroup = made.name.substringAfterLast('-'),
            sizeBytes = made.sizeBytes,
            bitrate = if (made.seeders % 4 == 0) made.sizeBytes / 1_000 else null,
            seeders = made.seeders,
            service = ServiceIds[made.service],
            cached = made.ready,
            indexer = made.tracker,
        )
}

/** The owner's three add-ons' answers for one film: [torrentio], [comet] and [stremThru] streams, as they answer. */
fun threeAddons(seed: Int, torrentio: Int, comet: Int, stremThru: Int): List<AddonResponse<List<Stream>>> {
    val made = SyntheticStreams(seed)
    return listOf(
        AddonResponse(addon("torrentio"), Outcome.Success(made.torrentio(torrentio))),
        AddonResponse(addon("comet"), Outcome.Success(made.comet(comet))),
        AddonResponse(addon("stremthru"), Outcome.Success(made.stremThru(stremThru))),
    )
}

/** AIOStreams' answer for one film, and its Search API's details. */
fun aiostreamsAnswer(seed: Int, count: Int): Pair<AddonResponse<List<Stream>>, List<SearchResult>> {
    val (streams, details) = SyntheticStreams(seed).aiostreams(count)
    val aio: Addon = addon("aiostreams", isAiostreams = true)
    return AddonResponse(aio, Outcome.Success(streams)) to details
}
