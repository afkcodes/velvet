package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.DolbyVisionPlayback
import codes.afk.velvet.core.model.DolbyVisionProfile
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.VideoCodec

/** A device that is told what it can do; by default it plays everything as made. */
class FakeDevice(
    private val dolbyVision: Map<DolbyVisionProfile, DolbyVisionPlayback> = emptyMap(),
    private val screen: Set<DynamicRange> = DynamicRange.entries.toSet(),
    private val maxHeight: Map<VideoCodec, Int> = emptyMap(),
) : PlaybackCapabilities {
    override fun dolbyVision(profile: DolbyVisionProfile) = dolbyVision[profile] ?: DolbyVisionPlayback.DolbyVision

    override fun showsHdr(format: DynamicRange) = format in screen

    override fun decodes(codec: VideoCodec, resolution: Resolution) =
        resolution.height <= (maxHeight[codec] ?: Resolution.Uhd.height)
}

/** Everything plays as made. */
val PlaysEverything: PlaybackCapabilities = FakeDevice()

/** The POCO F4: a Dolby Vision decoder that takes 5 and 8 but not 7, and a screen with every HDR format. */
val Phone: PlaybackCapabilities =
    FakeDevice(dolbyVision = mapOf(DolbyVisionProfile.Profile7 to DolbyVisionPlayback.BaseLayer))
