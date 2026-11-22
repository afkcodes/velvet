package codes.afk.velvet.feature.streams

import codes.afk.velvet.core.addons.resolutionOf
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
 * These streams with the preferred quality first: the ones at that height, then the nearest lower ones (best of what is
 * left under it), then the higher ones, and those that do not say last. A stream's height is what [detailsOf] (the
 * Search API) says, or else what its own text says (see [resolutionOf]). Within a group the add-on's own order stands;
 * with no preference ([PreferredQuality.Best]) nothing moves.
 */
internal fun List<Stream>.preferring(quality: PreferredQuality, detailsOf: (Stream) -> SearchResult?): List<Stream> {
    val wanted = quality.resolution?.height ?: return this
    return sortedBy { stream ->
        val height = resolutionOf(stream, detailsOf(stream))?.height
        when {
            height == null -> Int.MAX_VALUE
            height == wanted -> 0
            height < wanted -> wanted - height
            else -> wanted + height
        }
    }
}
