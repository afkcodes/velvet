package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PlaybackFit
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource

// Release names follow loose conventions ("Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR.TrueHD.Atmos.7.1-GRP"), and
// add-ons repeat them in a stream's name and description ("Torrentio\n4k DV | HDR"). A tag counts only as a whole word:
// a letter or digit beside it makes it part of another ("HDRip" is a source, not HDR), while dots, dashes, spaces and
// underscores separate words.
private const val BEFORE = """(?<![\p{L}\p{N}])"""
private const val AFTER = """(?![\p{L}\p{N}])"""

internal fun word(pattern: String) = Regex("$BEFORE(?:$pattern)$AFTER", RegexOption.IGNORE_CASE)

/**
 * A height in pixels; it says more than "4K" or "UHD", which also tag 1080p encodes of a UHD source, and "8K", which
 * also tags 4K releases of an 8K master.
 */
private val PixelHeights by
    part("pixelHeights") {
        word("4320p|2160p|1080p|720p|480p", anyOf("4320", "2160", "1080", "720", "480"))
    }
private val EightKWords by
    part("eightKWords") {
        word("8k", anyOf("8"))
    }
private val UhdWords by
    part("uhdWords") {
        word("4k|uhd", anyOf("4k", "uhd", ignoringCase = true))
    }

internal val DolbyVisionWords by
    part("dolbyVisionWords") {
        word("""(?:DV|DoVi)[578]?|Dolby[ ._-]?Vision""", anyOf("dv", "dovi", "dolby", ignoringCase = true))
    }
internal val Hdr10PlusWords by
    part("hdr10PlusWords") {
        Regex("""$BEFORE(?:HDR10\+|HDR10Plus$AFTER)""", RegexOption.IGNORE_CASE)
            .screenedBy(anyOf("hdr10", ignoringCase = true))
    }

/**
 * A bare "HDR" counts as HDR10: release names use it for HDR10, the format every HDR video carries at least, and name
 * HDR10+ and Dolby Vision outright. "HLG" and "SDR" are not counted.
 */
internal val Hdr10Words by
    part("hdr10Words") {
        word("HDR10|HDR", anyOf("hdr", ignoringCase = true))
    }

private val AtmosWords by
    part("atmosWords") {
        word("Atmos", anyOf("atmos", ignoringCase = true))
    }

/** The codecs a layout written with a space ("DDP5 1") follows. */
private const val LAYOUT_CODECS = """DDP|DD\+?|E?AC3|AAC|TrueHD|DTS(?:-HD)?(?: MA)?|FLAC|L?PCM|Opus|Atmos"""

/**
 * Channel layouts, each capturing its first digit: "7.1" and "5.1" alone or glued to a codec ("DDP5.1", "TrueHD.7.1",
 * "DTS-HD MA 5.1"), but never a number in a size or a bitrate ("5.1 GB"); "DDP5 1" and "DD+ 7 1", where an indexer
 * turned the name's dots into spaces, only after a codec; and "6CH" (5.1) and "8CH" (7.1).
 */
private val ChannelLayouts by
    part("channelLayouts") {
        listOf(
            Regex("""(?<!\p{N})([57])\.1(?!\p{N})(?!\s*(?:[KMGT]i?B|[KMG]bps|Mb/s))""", RegexOption.IGNORE_CASE)
                .screenedBy(anyOf("5.1", "7.1")),
            Regex("""$BEFORE(?:$LAYOUT_CODECS) ?([57]) 1(?!\p{N})""", RegexOption.IGNORE_CASE)
                .screenedBy(anyOf("5 1", "7 1")),
            word("""([68]) ?CH""", anyOf("6c", "6 c", "8c", "8 c", ignoringCase = true)),
        )
    }

// 8K is asked before 4K and UHD: it is sold as "8K UHD".
private fun resolutionIn(text: String): Resolution? =
    PixelHeights.find(text)?.let { match ->
        // The match is a height and its "p": "2160p".
        val height = match.value.dropLast(1).toInt()
        Resolution.entries.first { it.height == height }
    }
        ?: Resolution.EightK.takeIf { EightKWords.containsMatchIn(text) }
        ?: Resolution.Uhd.takeIf { UhdWords.containsMatchIn(text) }

private fun dynamicRangeIn(text: String): DynamicRange? =
    when {
        DolbyVisionWords.containsMatchIn(text) -> DynamicRange.DolbyVision
        Hdr10PlusWords.containsMatchIn(text) -> DynamicRange.Hdr10Plus
        Hdr10Words.containsMatchIn(text) -> DynamicRange.Hdr10
        else -> null
    }

private fun layoutOf(firstDigit: String): AudioFormat =
    if (firstDigit == "7" || firstDigit == "8") AudioFormat.Surround71 else AudioFormat.Surround51

private fun audioIn(text: String): AudioFormat? =
    if (AtmosWords.containsMatchIn(text)) {
        AudioFormat.Atmos
    } else {
        // The best layout any of them names.
        var best: AudioFormat? = null
        for (layout in ChannelLayouts) {
            for (match in layout.findAll(text)) {
                val named = layoutOf(firstDigit = match.group)
                if (best == null || named < best) best = named
            }
        }
        best
    }

/**
 * The resolution [stream]'s own words say: its file name's, which is the release's own name, else its name's and
 * description's. An add-on's formatted name can carry AIOStreams' rounded "2160p" ahead of the file's "4320p".
 */
private fun ownResolutionOf(stream: Stream): Resolution? =
    stream.hints.filename?.let(::resolutionIn) ?: resolutionIn(lines(stream.name, stream.description))

/**
 * The resolution [stream] says it has: the one AIOStreams' [detail] names, or else the one its own words name (its file
 * name's, else its name's and description's); null when none does. A height in pixels ("1080p") wins over "8K", "4K" or
 * "UHD". Its own 8K wins over the details: AIOStreams knows no height above 2160p and rounds 4320p down to it.
 */
public fun resolutionOf(stream: Stream, detail: SearchResult?): Resolution? {
    val own = ownResolutionOf(stream.forReading())
    if (own == Resolution.EightK) return own
    return detail?.resolution?.let(::resolutionIn) ?: own
}

/**
 * The Search API's details of [stream]: the result with the same link, or else the one with the same file name; null
 * when AIOStreams described no such release.
 */
public fun List<SearchResult>.detailsOf(stream: Stream): SearchResult? =
    firstOrNull { it.source != null && it.source == stream.source }
        ?: stream.hints.filename?.let { name -> firstOrNull { it.filename == name } }

/**
 * What one release offers: each of resolution, dynamic range and audio from AIOStreams' [detail] when it names one,
 * else from the stream's own text (see [resolutionOf]); null where neither says. Subtitles belong to the video, not to
 * one release, so `captions` is always false here.
 */
public fun qualityOf(stream: Stream, detail: SearchResult?): QualitySummary =
    stream.forReading().let { qualityOf(it, detail, it.text) }

/** [qualityOf] for a [stream] whose own words ([Stream.text]) are [text]. */
internal fun qualityOf(stream: Stream, detail: SearchResult?, text: String): QualitySummary =
    QualitySummary(
        resolution = resolutionOf(stream, detail),
        dynamicRange = detail?.visualTags?.let { dynamicRangeIn(it.joinToString(" ")) } ?: dynamicRangeIn(text),
        audio = detail?.audioTags?.let { audioIn(it.joinToString(" ")) } ?: audioIn(text),
        captions = false,
    )

/**
 * The best quality one video is offered in on [device], from what the add-ons answered for it ([answers]): for each of
 * resolution, dynamic range and audio, the best any release that plays here says it has, chosen on its own. A release
 * is a link (as the stream list shows); one that won't play here ([fitOf]: no decoder for its codec or height, Dolby
 * Vision 5 with none) is left out, as Play picks it only when nothing else plays, while one that plays reduced counts
 * (Dolby Vision 7 shown as HDR10 is still Dolby Vision). AIOStreams' releases are described by its Search API [details]
 * where they name a part, every release otherwise by its own text (see [resolutionOf]; a bare "HDR" counts as HDR10).
 * Nothing is guessed: a part no release names is null. Whether subtitles exist is not in the streams, so the caller
 * passes [captions]. Null when no add-on offered a link; when none of them plays here, every part is null. The streams'
 * words are read by [reader] (see [StreamReader]). Traced as `releases.summary` with the number of streams.
 */
public fun summarizeQuality(
    answers: List<AddonResponse<List<Stream>>>,
    details: List<SearchResult>,
    captions: Boolean,
    device: PlaybackCapabilities,
    reader: StreamReader = StreamReader(),
): QualitySummary? =
    traced({ "releases.summary n=${answers.streamCount}" }) {
        val links = answers.flatMap { response ->
            val known = if (response.addon.isAiostreams) details else emptyList()
            (response.outcome as? Outcome.Success)
                ?.value
                .orEmpty()
                .filter { it.source is StreamSource.Url }
                .map { reader.readingOf(it, known) }
        }
        if (links.isEmpty()) {
            null
        } else {
            val releases = links.filter { fitOf(it.traits, device) != PlaybackFit.WontPlay }.map { it.quality }
            QualitySummary(
                resolution = releases.mapNotNull { it.resolution }.minOrNull(),
                dynamicRange = releases.mapNotNull { it.dynamicRange }.minOrNull(),
                audio = releases.mapNotNull { it.audio }.minOrNull(),
                captions = captions,
            )
        }
    }
