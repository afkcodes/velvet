package codes.afk.velvet.core.addons

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * How long each kind of add-on request may take before it counts as "no answer". Streams get longer because AIOStreams
 * waits for its own sources; the Search API does the same work.
 */
public data class AddonTimeouts(
    val manifest: Duration = 5.seconds,
    val catalog: Duration = 5.seconds,
    val meta: Duration = 5.seconds,
    val subtitles: Duration = 5.seconds,
    val streams: Duration = 8.seconds,
    val search: Duration = 10.seconds,
)
