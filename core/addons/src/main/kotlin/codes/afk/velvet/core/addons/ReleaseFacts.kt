package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.ReleaseAvailability
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import java.math.BigDecimal

// What a release row says besides its quality: whether it can start at once, how big it is and what its file is called.
// AIOStreams' Search API says each of these outright; without it, add-ons write them into a stream's name and
// description by conventions that are read here. Nothing is read from a stream's link: it is a secret.

/**
 * Whether [stream] can start at once and through which service: what AIOStreams' [detail] says where it says it, else
 * what the stream's name and description sign (see [cacheSaidBy]: "[TB+]", "[TB download]", "[TB⚡]", "(Instant TB)",
 * "⚡Ready (TB)", "🎫"); [ReleaseAvailability.Unknown] when neither says.
 */
public fun availabilityOf(stream: Stream, detail: SearchResult?): ReleaseAvailability {
    val said = cacheSaidBy(stream.forReading())
    return ReleaseAvailability(
        cached = detail?.cached ?: said.cached,
        service = detail?.service?.lowercase() ?: said.service,
    )
}

/** A size as add-ons write it: "78.4 GB", "372 MB", "1.2 TiB". A bitrate ("12 Mbps") is not a size. */
private val SizeText by
    part("sizeText") {
        // The digits are taken whole (++): giving one back never lets a size match, so trying it was only time lost.
        Regex("""(?<![\p{L}\p{N}.,])(\d++(?:[.,]\d++)?) ?(TB|GB|MB|TiB|GiB|MiB)(?![\p{L}\p{N}/])""")
            .screenedBy(anyOf("B"))
    }

private val UnitBytes =
    mapOf(
        "TB" to BigDecimal("1e12"),
        "GB" to BigDecimal("1e9"),
        "MB" to BigDecimal("1e6"),
        "TiB" to BigDecimal(1L shl 40),
        "GiB" to BigDecimal(1L shl 30),
        "MiB" to BigDecimal(1L shl 20),
    )

/**
 * The size of [stream]'s file in bytes: what AIOStreams' [detail] says, else the stream's `videoSize` hint, else the
 * first size written in its name or description; null when nothing says.
 */
public fun sizeOf(stream: Stream, detail: SearchResult?): Long? =
    detail?.sizeBytes?.takeIf { it > 0 }
        ?: stream.hints.videoSize?.takeIf { it > 0 }
        ?: SizeText.find(stream.forReading().let { lines(it.name, it.description) })?.let { match ->
            val (number, unit) = match.destructured
            UnitBytes[unit]?.let { BigDecimal(number.replace(',', '.')).multiply(it).toLong() }
        }

/** The extensions a video file ends with; the release's name is the file's name without one. */
private val VideoExtension by
    part("videoExtension") {
        Regex("""\.(mkv|mp4|m4v|avi|mov|webm|ts|m2ts|wmv|flv)$""", RegexOption.IGNORE_CASE)
    }

/**
 * The release's name as its file is called, without the extension ("Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX"):
 * AIOStreams' [detail], else the stream's `filename` hint, else the first line of its description, which add-ons that
 * give no file name start with the release's name. The stream's own name is the add-on's label ("[TB+] AIOStreams 4K"),
 * not the release's, so it is never used. Null when none of them says.
 */
public fun releaseNameOf(stream: Stream, detail: SearchResult?): String? {
    val read = stream.forReading()
    val name = named(detail?.filename) ?: named(read.hints.filename) ?: named(read.description.firstLine())
    return name?.replace(VideoExtension, "")
}

/** [text] without the space around it; null when nothing is left. */
private fun named(text: String?): String? = text?.trim()?.takeIf(String::isNotEmpty)

private fun String?.firstLine(): String? = this?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }
