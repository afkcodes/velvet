package codes.afk.velvet.core.playback

import android.media.audiofx.AudioEffect
import java.util.UUID

/**
 * What the system's audio effects say about how it mixes a multichannel track down for an output that takes fewer
 * channels. Android's mixer (`AudioMixer::Track::prepareForDownmix`) tries the downmix effect first, for a layout of
 * channel positions, and only without one uses its own channel mix; the effect it takes is the first one of the downmix
 * type in the effects factory's list (`DownmixerBufferProvider::init`). [AudioEffect.queryEffects] reads that same
 * list, in that order, so it tells which implementation will downmix: AOSP's, or one a vendor (Dolby, say) put first.
 * It says nothing of which effects are attached to an output or a session now (DAX on the speaker): that would take an
 * effect opened on the output mix, which needs a permission Velvet doesn't hold.
 */
internal object SystemEffects {
    /** The downmix effect type (`EFFECT_UIID_DOWNMIX`, system/audio_effects/effect_downmix.h). */
    val DOWNMIX_TYPE: UUID = UUID.fromString("381e49cc-a858-4aa2-87f6-e8388e7601b2")

    /** Describes the system's downmix and Dolby's effects, for the log; one call to the audio service. */
    fun describe(): String = describe(AudioEffect.queryEffects().orEmpty())

    /** Describes [effects]: the first of the downmix type, which the mixer takes, and those Dolby implements. */
    fun describe(effects: Array<out AudioEffect.Descriptor>): String {
        val downmix = effects.firstOrNull { it.type == DOWNMIX_TYPE }
        val dolby = effects.filter { it.implementor.orEmpty().contains(DOLBY, ignoreCase = true) }
        val mixer = downmix?.let { "the downmix effect \"${it.name}\" by ${it.implementor}" } ?: "its own channel mix"
        val dolbyWords = dolby.joinToString { "\"${it.name}\"" }.ifEmpty { "none" }
        return "the system downmixes with $mixer; Dolby's effects here: $dolbyWords"
    }

    private const val DOLBY = "Dolby"
}
