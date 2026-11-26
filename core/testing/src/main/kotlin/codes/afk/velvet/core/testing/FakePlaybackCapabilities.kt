package codes.afk.velvet.core.testing

import codes.afk.velvet.core.model.DolbyVisionPlayback
import codes.afk.velvet.core.model.DolbyVisionProfile
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.VideoCodec

/**
 * A device that is told what it can do; by default it plays every release as made up to 4K on a 4K screen, and 8K for a
 * codec only when its [maxHeight] says so, as most devices do.
 */
public class FakePlaybackCapabilities(
    private val dolbyVision: Map<DolbyVisionProfile, DolbyVisionPlayback> = emptyMap(),
    private val screen: Set<DynamicRange> = DynamicRange.entries.toSet(),
    private val maxHeight: Map<VideoCodec, Int> = emptyMap(),
    private val screenLines: Int? = Resolution.Uhd.height,
) : PlaybackCapabilities {
    override fun dolbyVision(profile: DolbyVisionProfile): DolbyVisionPlayback =
        dolbyVision[profile] ?: DolbyVisionPlayback.DolbyVision

    override fun showsHdr(format: DynamicRange): Boolean = format in screen

    override fun decodes(codec: VideoCodec, resolution: Resolution): Boolean =
        resolution.height <= (maxHeight[codec] ?: Resolution.Uhd.height)

    override fun screenHeight(): Int? = screenLines
}
