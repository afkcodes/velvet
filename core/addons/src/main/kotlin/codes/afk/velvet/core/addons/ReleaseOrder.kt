package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream

private val PreferredQuality.resolution: Resolution?
    get() =
        when (this) {
            PreferredQuality.Best -> null
            PreferredQuality.Uhd -> Resolution.Uhd
            PreferredQuality.FullHd -> Resolution.FullHd
            PreferredQuality.Hd -> Resolution.Hd
        }

/**
 * How far [stream] is from [quality], for sorting: zero at that height, then the nearest lower ones (the best of what
 * is left under it), then the higher ones, and those that do not say last. A stream's height is what [detail] (the
 * Search API) says, or else what its own text says (see [resolutionOf]). With no preference ([PreferredQuality.Best])
 * every stream is equally near.
 */
public fun distanceFrom(quality: PreferredQuality, stream: Stream, detail: SearchResult?): Int =
    distanceFrom(quality, resolutionOf(stream, detail)?.height)

/** How far a release [height] lines tall (null: not said) is from [quality], as [distanceFrom] a stream. */
internal fun distanceFrom(quality: PreferredQuality, height: Int?): Int {
    val wanted = quality.resolution?.height ?: return 0
    return when {
        height == null -> Int.MAX_VALUE
        height == wanted -> 0
        height < wanted -> wanted - height
        else -> wanted + height
    }
}

/**
 * These streams with the preferred quality first (see [distanceFrom]). Within a group the add-on's own order stands;
 * with no preference ([PreferredQuality.Best]) nothing moves.
 */
public fun List<Stream>.preferring(quality: PreferredQuality, detailsOf: (Stream) -> SearchResult?): List<Stream> =
    if (quality == PreferredQuality.Best) this else sortedBy { distanceFrom(quality, it, detailsOf(it)) }
