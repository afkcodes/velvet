package codes.afk.velvet.core.playback

import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi

/** How Velvet's audio is described to the system; the player and the capability probe must agree on it. */
@OptIn(UnstableApi::class)
internal object PlaybackAudio {
    val attributes: AudioAttributes =
        AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build()

    /**
     * The most channels the device Velvet's audio plays on takes (2 for a phone's speakers, 6 for a 5.1 receiver), so
     * the stats can say when the system mixes the sound down; null when the system doesn't say (before Android 13, or a
     * device that lists no channel counts). One call to the audio service: read it when the output opens.
     */
    fun deviceChannels(context: Context): Int? =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            null
        } else {
            context
                .getSystemService(AudioManager::class.java)
                ?.getAudioDevicesForAttributes(attributes.platformAudioAttributes)
                ?.firstOrNull()
                ?.channelCounts
                ?.maxOrNull()
        }
}
