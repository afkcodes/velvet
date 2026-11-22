package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource

/**
 * The streams Velvet shows from [addon] (ADR 0003): playable URLs, and external links to open elsewhere. Raw torrents
 * only from AIOStreams, which resolves them; torrent add-ons belong inside AIOStreams. YouTube links have no player.
 */
internal fun List<Stream>.shownFrom(addon: Addon): List<Stream> = filter {
    when (it.source) {
        is StreamSource.Url,
        is StreamSource.External -> true
        is StreamSource.Torrent -> addon.isAiostreams
        is StreamSource.YouTube -> false
    }
}
