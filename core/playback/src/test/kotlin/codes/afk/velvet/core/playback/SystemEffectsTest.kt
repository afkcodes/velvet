package codes.afk.velvet.core.playback

import android.media.audiofx.AudioEffect
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowAudioEffect

/**
 * What the system's effects say about its downmix, as the effects factory lists them (Robolectric's stands in for the
 * device's, in the order they were added, as the factory keeps its list).
 */
@RunWith(RobolectricTestRunner::class)
class SystemEffectsTest {
    private val equalizerType = UUID.fromString("0bed4300-ddd6-11db-8f34-0002a5d5c51b")

    private fun effect(type: UUID, name: String, implementor: String) =
        AudioEffect.Descriptor(type.toString(), UUID.randomUUID().toString(), "Insert", name, implementor)

    @After fun forget() = ShadowAudioEffect.reset()

    @Test
    fun `the downmix the mixer takes is the first of the downmix type, and Dolby's effects are named`() {
        ShadowAudioEffect.addEffect(effect(equalizerType, "Equalizer", "The Android Open Source Project"))
        ShadowAudioEffect.addEffect(effect(SystemEffects.DOWNMIX_TYPE, "DAP Downmix", "Dolby Laboratories"))
        ShadowAudioEffect.addEffect(
            effect(SystemEffects.DOWNMIX_TYPE, "Multichannel Downmix To Stereo", "The Android Open Source Project")
        )
        ShadowAudioEffect.addEffect(effect(UUID.randomUUID(), "DAP", "Dolby Laboratories"))

        assertEquals(
            "the system downmixes with the downmix effect \"DAP Downmix\" by Dolby Laboratories; " +
                "Dolby's effects here: \"DAP Downmix\", \"DAP\"",
            SystemEffects.describe(),
        )
    }

    @Test
    fun `with no downmix effect the mixer mixes itself, and a device without Dolby says so`() {
        ShadowAudioEffect.addEffect(effect(equalizerType, "Equalizer", "The Android Open Source Project"))

        assertEquals(
            "the system downmixes with its own channel mix; Dolby's effects here: none",
            SystemEffects.describe(),
        )
    }
}
