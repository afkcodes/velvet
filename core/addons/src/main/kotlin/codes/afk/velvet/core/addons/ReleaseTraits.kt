package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.DolbyVisionProfile
import codes.afk.velvet.core.model.DolbyVisionTrait
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.ReleaseSource
import codes.afk.velvet.core.model.ReleaseTraits
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.VideoCodec

// What playing a release takes, read the way [qualityOf] reads it: from the release's name, description and file name
// and AIOStreams' Search API details. Only the Dolby Vision profile is inferred, because names almost never say it.

private val Codecs by
    part("codecs") {
        listOf(
            VideoCodec.Av1 to word("AV1", anyOf("av1", ignoringCase = true)),
            VideoCodec.Hevc to word("""x265|H[ .]?265|HEVC""", anyOf("265", "hevc", ignoringCase = true)),
            VideoCodec.Avc to word("""x264|H[ .]?264|AVC""", anyOf("264", "avc", ignoringCase = true)),
        )
    }

// A profile the name states: "P7", "Profile.8", "P8.1", "DV7", "dvhe.07", and the two layers only a profile 7 disc
// has, "FEL" and "MEL". A word on its own ("P5"), so "DDP5.1" is not one.
private val StatedProfiles by
    part("statedProfiles") {
        listOf(
            DolbyVisionProfile.Profile7 to
                word(
                    """P(?:rofile)?[ ._-]?7|(?:DV|DoVi)7|dvhe\.0?7|FEL|MEL""",
                    anyOf("7", "fel", "mel", ignoringCase = true),
                ),
            DolbyVisionProfile.Profile8 to
                word("""P(?:rofile)?[ ._-]?8(?:\.[14])?|(?:DV|DoVi)8|dvh[e1]\.0?8""", anyOf("8")),
            DolbyVisionProfile.Profile5 to word("""P(?:rofile)?[ ._-]?5|(?:DV|DoVi)5|dvhe\.0?5""", anyOf("5")),
        )
    }

// A disc as it was pressed. A BluRay with an encoder named (x264, x265) is a re-encode, which keeps no enhancement
// layer, so it is not one.
private val DiscWords by
    part("discWords") {
        word("""REMUX|BD[ ._-]?Remux|UHD[ ._-]?BD|BDMV|BD""", anyOf("remux", "bd", ignoringCase = true))
    }
private val BluRayWords by
    part("bluRayWords") {
        word("""Blu[ ._-]?Ray""", anyOf("blu", ignoringCase = true))
    }
private val EncoderWords by
    part("encoderWords") {
        word("""x26[45]""", anyOf("x26", ignoringCase = true))
    }
private val WebWords by
    part("webWords") {
        word("""WEB[ ._-]?DL|WEB[ ._-]?Rip|WEB""", anyOf("web", ignoringCase = true))
    }
private val RemuxWords by
    part("remuxWords") {
        word("""REMUX|BD[ ._-]?Remux""", anyOf("remux", ignoringCase = true))
    }
private val WebRipWords by
    part("webRipWords") {
        word("""WEB[ ._-]?Rip""", anyOf("rip", ignoringCase = true))
    }
private val HdrWords by
    part("hdrWords") {
        Regex("${Hdr10Words.regex.pattern}|${Hdr10PlusWords.regex.pattern}", RegexOption.IGNORE_CASE)
            .screenedBy(anyOf("hdr", ignoringCase = true))
    }

/** Everything a release says about itself in words, for the traits to be read from: its own [text], and [detail]'s. */
private fun descriptionOf(text: String, detail: SearchResult?): String =
    if (detail == null) text
    else lines(text, detail.filename, detail.quality, detail.encode, detail.visualTags.joinToString(" "))

private fun codecIn(text: String): VideoCodec? =
    Codecs.mapNotNull { (codec, pattern) -> pattern.find(text)?.let { codec to it.range.first } }
        .minByOrNull { it.second }
        ?.first

/**
 * The Dolby Vision profile of a release that is Dolby Vision. A profile the [text] states wins (see [StatedProfiles]).
 * Otherwise it is a guess from what the profiles usually come with:
 * - a disc (a remux, "UHD BD", a BluRay that is not an x264/x265 re-encode) is profile 7;
 * - with HDR10 named ("DV HDR10", "HDR10+DV", "DV.HDR"), it is an 8.1 hybrid: profile 8;
 * - a web release (WEB-DL, WEBRip) with no HDR10 named is profile 5, which has no base layer;
 * - anything else (no source named, a re-encode) is profile 8, the most common of the three.
 */
private fun dolbyVisionIn(text: String): DolbyVisionTrait {
    StatedProfiles.firstOrNull { (_, pattern) -> pattern.containsMatchIn(text) }
        ?.let {
            return DolbyVisionTrait(it.first, stated = true)
        }
    val disc =
        DiscWords.containsMatchIn(text) || (BluRayWords.containsMatchIn(text) && !EncoderWords.containsMatchIn(text))
    val profile =
        when {
            disc -> DolbyVisionProfile.Profile7
            HdrWords.containsMatchIn(text) -> DolbyVisionProfile.Profile8
            WebWords.containsMatchIn(text) -> DolbyVisionProfile.Profile5
            else -> DolbyVisionProfile.Profile8
        }
    return DolbyVisionTrait(profile, stated = false)
}

/**
 * How the release called [name] was made, as its name says (a remux, a BluRay re-encoded, a WEB-DL or a WEBRip); null
 * when it says none of them, or there is no name. A list asks this of one release (what Play picks), not of them all.
 */
public fun releaseSourceOf(name: String?): ReleaseSource? {
    val text = name ?: return null
    return when {
        RemuxWords.containsMatchIn(text) -> ReleaseSource.Remux
        BluRayWords.containsMatchIn(text) -> ReleaseSource.BluRay
        WebRipWords.containsMatchIn(text) -> ReleaseSource.WebRip
        WebWords.containsMatchIn(text) -> ReleaseSource.WebDl
        else -> null
    }
}

/**
 * What playing [stream] takes, as far as its name, description, file name and AIOStreams' [detail] say: its codec, its
 * resolution and its dynamic range (the latter two as [qualityOf] reads them), and when it is Dolby Vision, the
 * profile, which is a guess unless the name states it (see [DolbyVisionTrait.stated]).
 */
public fun traitsOf(stream: Stream, detail: SearchResult?): ReleaseTraits {
    val read = stream.forReading()
    val text = read.text
    return traitsOf(detail, qualityOf(read, detail, text), text)
}

/** [traitsOf] a stream whose own words ([Stream.text]) are [own] and whose [quality] is read already. */
internal fun traitsOf(detail: SearchResult?, quality: QualitySummary, own: String): ReleaseTraits {
    val text = descriptionOf(own, detail)
    return ReleaseTraits(
        videoCodec = codecIn(text),
        resolution = quality.resolution,
        dynamicRange = quality.dynamicRange,
        dolbyVision = if (quality.dynamicRange == DynamicRange.DolbyVision) dolbyVisionIn(text) else null,
    )
}
