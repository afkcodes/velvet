package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.DolbyVisionPlayback
import codes.afk.velvet.core.model.DolbyVisionTrait
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PlaybackFit
import codes.afk.velvet.core.model.ReleaseTraits
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.VideoCodec

/**
 * How well a release with these [traits] plays on [device]. What a release does not say counts for it: nothing is
 * assumed lost.
 * - It won't play when the device has no decoder for its codec at its height (see [decodes]), or has none for its Dolby
 *   Vision profile and the profile has no base layer to fall back on (profile 5).
 * - It plays reduced when Dolby Vision is shown as its HDR10 base layer or as HDR10 on a screen without Dolby Vision,
 *   and when HDR meets a screen without HDR. HDR10+ on a screen that shows HDR10 only is made: it shows the same
 *   picture minus its scene-by-scene metadata, which is not worth ranking a release below an SDR one for.
 * - Otherwise it plays as made. Sound is not weighed (see [PlaybackCapabilities]).
 */
public fun fitOf(traits: ReleaseTraits, device: PlaybackCapabilities): PlaybackFit {
    if (!decodes(traits, device)) return PlaybackFit.WontPlay
    return when (traits.dynamicRange) {
        null -> PlaybackFit.AsMade
        DynamicRange.DolbyVision -> dolbyVisionFit(traits.dolbyVision, device)
        DynamicRange.Hdr10Plus -> shown(device.showsHdr(DynamicRange.Hdr10Plus) || device.showsHdr(DynamicRange.Hdr10))
        DynamicRange.Hdr10 -> shown(device.showsHdr(DynamicRange.Hdr10))
    }
}

/**
 * Whether [device] decodes a release with these [traits]. An unsaid height counts as the lowest and an unsaid codec as
 * any the device has, so such a release fails only where no codec plays its height: an 8K upscale that names no codec,
 * on a device whose decoders stop at 4K.
 */
private fun decodes(traits: ReleaseTraits, device: PlaybackCapabilities): Boolean {
    val height = traits.resolution ?: Resolution.Sd
    val codecs = traits.videoCodec?.let(::listOf) ?: VideoCodec.entries
    return codecs.any { device.decodes(it, height) }
}

private fun shown(shownAsMade: Boolean) = if (shownAsMade) PlaybackFit.AsMade else PlaybackFit.Reduced

private fun dolbyVisionFit(dolbyVision: DolbyVisionTrait?, device: PlaybackCapabilities): PlaybackFit =
    when (dolbyVision?.let { device.dolbyVision(it.profile) }) {
        null -> PlaybackFit.AsMade
        DolbyVisionPlayback.None -> PlaybackFit.WontPlay
        DolbyVisionPlayback.BaseLayer -> PlaybackFit.Reduced
        DolbyVisionPlayback.DolbyVision -> shown(device.showsHdr(DynamicRange.DolbyVision))
    }
