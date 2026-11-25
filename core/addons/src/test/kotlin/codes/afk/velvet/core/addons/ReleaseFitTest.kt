package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.DolbyVisionPlayback
import codes.afk.velvet.core.model.DolbyVisionProfile
import codes.afk.velvet.core.model.DolbyVisionTrait
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackFit
import codes.afk.velvet.core.model.ReleaseTraits
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.VideoCodec
import org.junit.Assert.assertEquals
import org.junit.Test

/** How well a release plays on a device: as made, reduced or not at all. */
class ReleaseFitTest {
    private fun traits(
        codec: VideoCodec? = VideoCodec.Hevc,
        resolution: Resolution? = Resolution.Uhd,
        range: DynamicRange? = null,
        profile: DolbyVisionProfile? = null,
    ) = ReleaseTraits(codec, resolution, range, profile?.let { DolbyVisionTrait(it, stated = false) })

    private fun dolbyVision(profile: DolbyVisionProfile) = traits(range = DynamicRange.DolbyVision, profile = profile)

    private val baseLayerOnly =
        FakeDevice(dolbyVision = DolbyVisionProfile.entries.associateWith { DolbyVisionPlayback.BaseLayer })
    private val noDolbyVision = FakeDevice(dolbyVision = mapOf(DolbyVisionProfile.Profile5 to DolbyVisionPlayback.None))

    @Test
    fun `a release that says nothing special plays as made`() {
        assertEquals(PlaybackFit.AsMade, fitOf(traits(null, null), Phone))
        assertEquals(PlaybackFit.AsMade, fitOf(traits(), Phone))
    }

    @Test
    fun `Dolby Vision plays as made when a decoder takes the profile and the screen shows it`() {
        assertEquals(PlaybackFit.AsMade, fitOf(dolbyVision(DolbyVisionProfile.Profile8), Phone))
        assertEquals(PlaybackFit.AsMade, fitOf(dolbyVision(DolbyVisionProfile.Profile5), Phone))
        assertEquals(PlaybackFit.AsMade, fitOf(dolbyVision(DolbyVisionProfile.Profile7), PlaysEverything))
    }

    @Test
    fun `Dolby Vision 7 on a phone that has no decoder for it plays reduced, as its base layer`() {
        assertEquals(PlaybackFit.Reduced, fitOf(dolbyVision(DolbyVisionProfile.Profile7), Phone))
    }

    @Test
    fun `Dolby Vision on a screen without Dolby Vision plays reduced, as HDR10`() {
        val hdr10Screen = FakeDevice(screen = setOf(DynamicRange.Hdr10, DynamicRange.Hdr10Plus))

        assertEquals(PlaybackFit.Reduced, fitOf(dolbyVision(DolbyVisionProfile.Profile8), hdr10Screen))
    }

    @Test
    fun `Dolby Vision profile 5 with no decoder does not play`() {
        assertEquals(PlaybackFit.WontPlay, fitOf(dolbyVision(DolbyVisionProfile.Profile5), noDolbyVision))
        assertEquals(PlaybackFit.Reduced, fitOf(dolbyVision(DolbyVisionProfile.Profile8), baseLayerOnly))
    }

    @Test
    fun `HDR on a screen without HDR plays reduced`() {
        val sdrScreen = FakeDevice(screen = emptySet())

        assertEquals(PlaybackFit.Reduced, fitOf(traits(range = DynamicRange.Hdr10), sdrScreen))
        assertEquals(PlaybackFit.Reduced, fitOf(traits(range = DynamicRange.Hdr10Plus), sdrScreen))
        assertEquals(PlaybackFit.AsMade, fitOf(traits(range = null), sdrScreen))
    }

    @Test
    fun `HDR10 plus on a screen with HDR10 only is shown as HDR10 and counts as made`() {
        val hdr10Screen = FakeDevice(screen = setOf(DynamicRange.Hdr10))

        assertEquals(PlaybackFit.AsMade, fitOf(traits(range = DynamicRange.Hdr10Plus), hdr10Screen))
    }

    @Test
    fun `a codec the device has no decoder for does not play`() {
        val noAv1 = FakeDevice(maxHeight = mapOf(VideoCodec.Av1 to 0))

        assertEquals(PlaybackFit.WontPlay, fitOf(traits(VideoCodec.Av1, Resolution.FullHd), noAv1))
        assertEquals(PlaybackFit.AsMade, fitOf(traits(VideoCodec.Hevc, Resolution.FullHd), noAv1))
    }

    @Test
    fun `a resolution above the decoder's maximum does not play`() {
        val fullHdOnly = FakeDevice(maxHeight = mapOf(VideoCodec.Hevc to 1080))

        assertEquals(PlaybackFit.WontPlay, fitOf(traits(VideoCodec.Hevc, Resolution.Uhd), fullHdOnly))
        assertEquals(PlaybackFit.AsMade, fitOf(traits(VideoCodec.Hevc, Resolution.FullHd), fullHdOnly))
    }

    @Test
    fun `8K on a device whose decoders stop at 4K does not play, whether or not it names its codec`() {
        assertEquals(PlaybackFit.WontPlay, fitOf(traits(VideoCodec.Hevc, Resolution.EightK), Phone))
        assertEquals(PlaybackFit.WontPlay, fitOf(traits(null, Resolution.EightK), Phone))
        assertEquals(PlaybackFit.AsMade, fitOf(traits(null, Resolution.Uhd), Phone))
    }

    @Test
    fun `8K plays where a decoder takes it, and a codec the name leaves out counts as that one`() {
        val eightK = FakeDevice(maxHeight = mapOf(VideoCodec.Hevc to Resolution.EightK.height))

        assertEquals(PlaybackFit.AsMade, fitOf(traits(VideoCodec.Hevc, Resolution.EightK), eightK))
        assertEquals(PlaybackFit.AsMade, fitOf(traits(null, Resolution.EightK), eightK))
        assertEquals(PlaybackFit.WontPlay, fitOf(traits(VideoCodec.Av1, Resolution.EightK), eightK))
    }

    @Test
    fun `an unsaid codec does not play only where no codec plays its height`() {
        val fullHdOnly = FakeDevice(maxHeight = VideoCodec.entries.associateWith { Resolution.FullHd.height })

        assertEquals(PlaybackFit.WontPlay, fitOf(traits(null, Resolution.Uhd), fullHdOnly))
        assertEquals(PlaybackFit.AsMade, fitOf(traits(null, Resolution.FullHd), fullHdOnly))
        assertEquals(PlaybackFit.AsMade, fitOf(traits(null, null), fullHdOnly))
    }

    @Test
    fun `an unsaid resolution is not held against the codec that plays at any size`() {
        assertEquals(PlaybackFit.AsMade, fitOf(traits(VideoCodec.Hevc, null), Phone))
    }

    @Test
    fun `not playing outranks playing reduced`() {
        val bothWrong = FakeDevice(maxHeight = mapOf(VideoCodec.Hevc to 1080), screen = emptySet())

        assertEquals(PlaybackFit.WontPlay, fitOf(traits(range = DynamicRange.Hdr10), bothWrong))
    }
}
