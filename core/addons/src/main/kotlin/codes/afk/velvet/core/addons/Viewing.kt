package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.PreferredQuality
import kotlin.time.Duration

/**
 * What a viewing asks of a video's releases beyond what the device plays: the viewer's preferred [quality] and
 * [audioLanguages] (codes as `eng` and `en`), the sustained [speedBps] of the connection it is watched over (null until
 * it has been measured) and the video's [runtime] (null when its meta doesn't say), from which a release's bitrate is
 * known.
 */
public data class Viewing(
    val quality: PreferredQuality = PreferredQuality.Best,
    val audioLanguages: List<String> = emptyList(),
    val speedBps: Long? = null,
    val runtime: Duration? = null,
)
