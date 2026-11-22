package codes.afk.velvet.feature.streams

import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Stream
import java.util.Locale

private const val UHD = 2160
private const val FULL_HD = 1080
private const val HD = 720
private const val SD = 480

/** The words a stream's own text may name its resolution with ("Torrentio\n4k DV | HDR", "1080p"), by height. */
private val Heights: Map<String, Int> =
    mapOf("2160p" to UHD, "4k" to UHD, "uhd" to UHD, "1080p" to FULL_HD, "720p" to HD, "480p" to SD)

private val ResolutionWords = Regex("""(?i)\b(2160p|4k|uhd|1080p|720p|480p)\b""")

/** The picture height a stream says it has, from the Search API's detail or else from its own text; null if unsaid. */
private fun Stream.height(known: String?): Int? =
    (known ?: ResolutionWords.find("$name $description")?.value)?.lowercase(Locale.ROOT)?.let(Heights::get)

private val PreferredQuality.height: Int?
    get() =
        when (this) {
            PreferredQuality.Best -> null
            PreferredQuality.Uhd -> UHD
            PreferredQuality.FullHd -> FULL_HD
            PreferredQuality.Hd -> HD
        }

/**
 * These streams with the preferred quality first: the ones at that height, then the nearest lower ones (best of what is
 * left under it), then the higher ones, and those that do not say last. Within a group the add-on's own order stands;
 * with no preference ([PreferredQuality.Best]) nothing moves.
 */
internal fun List<Stream>.preferring(quality: PreferredQuality, knownHeight: (Stream) -> String?): List<Stream> {
    val wanted = quality.height ?: return this
    return sortedBy { stream ->
        val height = stream.height(knownHeight(stream))
        when {
            height == null -> Int.MAX_VALUE
            height == wanted -> 0
            height < wanted -> wanted - height
            else -> wanted + height
        }
    }
}
